package com.example.data.anki

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.CardState
import com.example.data.model.Flashcard
import com.example.data.model.FlashcardDeck
import com.example.data.model.ParsedAnkiCard
import com.example.data.model.ParsedAnkiDeck
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class AnkiArchiveResult(
    val format: String,
    val decks: List<ParsedAnkiDeck>,
    val extractedMediaCount: Int
)

/**
 * Full Anki .apkg and .colpkg package importer and exporter.
 * Uses Android Storage Access Framework URIs (zero storage permissions required),
 * standard ZIP I/O, and Android SQLiteDatabase to parse and generate authentic
 * Anki collection.anki2 / collection.anki21 databases and media bundles.
 */
class AnkiPackageManager(private val context: Context) {

    private val mediaRootDir: File
        get() = File(context.filesDir, "anki_media").apply { if (!exists()) mkdirs() }

    fun resolveMediaFile(fileName: String): File? {
        val safeName = File(fileName).name
        if (safeName.isBlank()) return null
        val candidate = File(mediaRootDir, safeName)
        return if (candidate.exists() && candidate.isFile) candidate else null
    }

    fun savePickedImageToMedia(uri: Uri): String? {
        return try {
            val ext = context.contentResolver.getType(uri)
                ?.substringAfterLast('/')
                ?.takeIf { it in listOf("png", "jpg", "jpeg", "webp") }
                ?: "png"
            val fileName = "io_${System.currentTimeMillis()}.$ext"
            val destFile = File(mediaRootDir, fileName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            if (destFile.exists() && destFile.length() > 0L) fileName else null
        } catch (_: Exception) {
            null
        }
    }

    fun ensureBundledDiagramFile(drawableResId: Int, targetFileName: String = "neuro_anatomy_diagram.png"): String? {
        return try {
            val destFile = File(mediaRootDir, targetFileName)
            if (!destFile.exists() || destFile.length() == 0L) {
                context.resources.openRawResource(drawableResId).use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output)
                    }
                }
            }
            if (destFile.exists() && destFile.length() > 0L) targetFileName else null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun importPackage(uri: Uri): Result<AnkiArchiveResult> = withContext(Dispatchers.IO) {
        val tempDir = File(context.cacheDir, "anki_import_${System.currentTimeMillis()}")
        try {
            tempDir.mkdirs()
            val detectedFormat = detectFormatFromUri(uri)

            // 1. Extract ZIP archive safely (preventing Zip Slip path traversal)
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalArgumentException("Unable to open selected package file."))

            var hasAnki21 = false
            var hasAnki2 = false
            var hasAnki21b = false

            inputStream.use { rawStream ->
                ZipInputStream(BufferedInputStream(rawStream)).use { zis ->
                    var entry: ZipEntry? = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val entryName = entry.name.trimStart('/')
                            val safeLeaf = File(entryName).name
                            if (safeLeaf.isNotBlank() && !entryName.contains("..")) {
                                when (safeLeaf) {
                                    "collection.anki21" -> hasAnki21 = true
                                    "collection.anki2" -> hasAnki2 = true
                                    "collection.anki21b" -> hasAnki21b = true
                                }
                                val target = File(tempDir, safeLeaf)
                                FileOutputStream(target).use { fos ->
                                    zis.copyTo(fos)
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }

            val dbFile = when {
                hasAnki21 -> File(tempDir, "collection.anki21")
                hasAnki2 -> File(tempDir, "collection.anki2")
                hasAnki21b -> return@withContext Result.failure(
                    UnsupportedOperationException(
                        "This package uses Anki 23+ Zstandard (.anki21b) compression. " +
                            "In Anki Desktop, export with 'Support older Anki versions' enabled."
                    )
                )
                else -> return@withContext Result.failure(
                    IllegalArgumentException("Invalid Anki package: no collection.anki2 or collection.anki21 database found.")
                )
            }

            // 2. Extract referenced media files mapped via the `media` JSON table
            val extractedMediaCount = extractMediaManifest(tempDir)

            // 3. Parse SQLite tables (col, notes, cards)
            val parsedDecks = parseAnkiSqlite(dbFile)
            if (parsedDecks.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("No flashcards were found inside this package.")
                )
            }

            Result.success(
                AnkiArchiveResult(
                    format = detectedFormat,
                    decks = parsedDecks,
                    extractedMediaCount = extractedMediaCount
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    suspend fun exportPackage(
        uri: Uri,
        decks: List<FlashcardDeck>,
        cardsByDeckId: Map<String, List<Flashcard>>,
        isCollectionPackage: Boolean
    ): Result<Int> = withContext(Dispatchers.IO) {
        val tempDir = File(context.cacheDir, "anki_export_${System.currentTimeMillis()}")
        try {
            if (decks.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("No decks available to export."))
            }
            tempDir.mkdirs()

            val dbFileName = if (isCollectionPackage) "collection.anki21" else "collection.anki2"
            val dbFile = File(tempDir, dbFileName)
            val mediaFilesToPack = linkedSetOf<File>()
            var totalCardsWritten = 0

            val db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
            db.use { sqlite ->
                createAnkiSchema(sqlite)

                val nowSec = System.currentTimeMillis() / 1000L
                val crtSec = nowSec - 86400L // collection creation epoch baseline
                val basicModelId = 1607392319001L
                val clozeModelId = 1607392319002L
                val imageOcclusionModelId = 1607392319003L

                val decksJson = JSONObject()
                val deckIdToLong = mutableMapOf<String, Long>()
                var nextDeckLongId = 1700000001000L

                decks.forEach { deck ->
                    val numericDid = nextDeckLongId++
                    deckIdToLong[deck.id] = numericDid
                    decksJson.put(
                        numericDid.toString(),
                        JSONObject().apply {
                            put("id", numericDid)
                            put("name", deck.name.ifBlank { "Untitled Deck" })
                            put("desc", deck.description)
                            put("mod", nowSec)
                            put("usn", -1)
                            put("lrnToday", JSONArray(listOf(0, 0)))
                            put("revToday", JSONArray(listOf(0, 0)))
                            put("newToday", JSONArray(listOf(0, 0)))
                            put("timeToday", JSONArray(listOf(0, 0)))
                            put("collapsed", false)
                            put("dyn", 0)
                            put("conf", 1)
                        }
                    )
                }

                // Include Default deck entry required by Anki schema
                if (!decksJson.has("1")) {
                    decksJson.put(
                        "1",
                        JSONObject().apply {
                            put("id", 1L)
                            put("name", "Default")
                            put("desc", "")
                            put("mod", nowSec)
                            put("usn", -1)
                            put("collapsed", false)
                            put("dyn", 0)
                            put("conf", 1)
                        }
                    )
                }

                val modelsJson = buildDefaultAnkiModelsJson(basicModelId, clozeModelId, imageOcclusionModelId, nowSec)
                val colValues = ContentValues().apply {
                    put("id", 1L)
                    put("crt", crtSec)
                    put("mod", System.currentTimeMillis())
                    put("scm", System.currentTimeMillis())
                    put("ver", 11)
                    put("dty", 0)
                    put("usn", 0)
                    put("ls", 0)
                    put("conf", buildDefaultConfJson().toString())
                    put("models", modelsJson.toString())
                    put("decks", decksJson.toString())
                    put("dconf", buildDefaultDeckConfJson().toString())
                    put("tags", "{}")
                }
                sqlite.insertOrThrow("col", null, colValues)

                var noteIdSeq = System.currentTimeMillis()
                var cardIdSeq = System.currentTimeMillis() + 100000L

                sqlite.beginTransaction()
                try {
                    decks.forEach { deck ->
                        val numericDid = deckIdToLong[deck.id] ?: 1L
                        val deckCards = cardsByDeckId[deck.id].orEmpty()
                        deckCards.forEachIndexed { index, card ->
                            val nid = noteIdSeq++
                            val cid = cardIdSeq++
                            val isImageOcclusion = card.noteType == "image_occlusion"
                            val isCloze = card.noteType == "cloze"
                            val mid = when {
                                isImageOcclusion -> imageOcclusionModelId
                                isCloze -> clozeModelId
                                else -> basicModelId
                            }

                            val imgSuffix = card.mediaFiles.mapNotNull { fileName ->
                                val f = resolveMediaFile(fileName)
                                if (f != null) {
                                    mediaFilesToPack.add(f)
                                    "<img src=\"${f.name}\">"
                                } else {
                                    null
                                }
                            }.joinToString("")

                            val flds = if (isImageOcclusion) {
                                val parsedIo = ImageOcclusionHelper.parseFrontPayload(card.front)
                                val occlusionTokens = parsedIo.rects.joinToString(" ") { it.toAnkiToken() }
                                val primaryImgTag = card.mediaFiles.firstOrNull()?.let { fileName ->
                                    val f = resolveMediaFile(fileName)
                                    if (f != null) {
                                        mediaFilesToPack.add(f)
                                        "<img src=\"${f.name}\">"
                                    } else ""
                                } ?: ""
                                listOf(
                                    occlusionTokens,
                                    primaryImgTag,
                                    parsedIo.headerPrompt,
                                    card.back
                                ).joinToString("\u001F")
                            } else {
                                val brImgSuffix = if (imgSuffix.isNotEmpty()) "<br>$imgSuffix" else ""
                                "${card.front}$brImgSuffix\u001F${card.back}"
                            }

                            val noteValues = ContentValues().apply {
                                put("id", nid)
                                put("guid", UUID.randomUUID().toString().take(10))
                                put("mid", mid)
                                put("mod", nowSec)
                                put("usn", -1)
                                put("tags", if (card.tags.isEmpty()) "" else " ${card.tags.joinToString(" ")} ")
                                put("flds", flds)
                                put("sfld", card.front.take(80))
                                put("csum", (card.front.hashCode().toLong() and 0xFFFFFFFFL))
                                put("flags", 0)
                                put("data", "")
                            }
                            sqlite.insertOrThrow("notes", null, noteValues)

                            val ankiType = when (card.cardStateEnum()) {
                                CardState.NEW -> 0
                                CardState.LEARNING -> 1
                                CardState.REVIEW -> 2
                                CardState.RELEARNING -> 3
                            }
                            val ankiQueue = if (card.suspended) -1 else ankiType
                            val ankiDue = when (card.cardStateEnum()) {
                                CardState.NEW -> (index + 1).toLong()
                                CardState.LEARNING, CardState.RELEARNING -> (card.dueAtMillis / 1000L).coerceAtLeast(nowSec)
                                CardState.REVIEW -> {
                                    val dueSec = card.dueAtMillis / 1000L
                                    ((dueSec - crtSec) / 86400L).coerceAtLeast(0L)
                                }
                            }

                            val cardValues = ContentValues().apply {
                                put("id", cid)
                                put("nid", nid)
                                put("did", numericDid)
                                put("ord", 0)
                                put("mod", nowSec)
                                put("usn", -1)
                                put("type", ankiType)
                                put("queue", ankiQueue)
                                put("due", ankiDue)
                                put("ivl", card.intervalDays)
                                put("factor", (card.easeFactor * 1000.0).toInt().coerceIn(1300, 5000))
                                put("reps", card.repetitions)
                                put("lapses", card.lapses)
                                put("left", 0)
                                put("odue", 0)
                                put("odid", 0)
                                put("flags", 0)
                                put("data", "{}")
                            }
                            sqlite.insertOrThrow("cards", null, cardValues)
                            totalCardsWritten++
                        }
                    }
                    sqlite.setTransactionSuccessful()
                } finally {
                    sqlite.endTransaction()
                }
            }

            // Package database + media JSON + binary media files into ZIP archive
            val outputStream = context.contentResolver.openOutputStream(uri)
                ?: return@withContext Result.failure(IllegalArgumentException("Unable to write to destination file."))

            outputStream.use { rawOut ->
                ZipOutputStream(BufferedOutputStream(rawOut)).use { zos ->
                    // Write collection database (write both collection.anki2 and collection.anki21 for maximum compatibility)
                    writeFileToZip(zos, dbFile, "collection.anki2")
                    if (isCollectionPackage) {
                        writeFileToZip(zos, dbFile, "collection.anki21")
                    }

                    val mediaMapJson = JSONObject()
                    mediaFilesToPack.forEachIndexed { idx, file ->
                        val key = idx.toString()
                        mediaMapJson.put(key, file.name)
                        writeFileToZip(zos, file, key)
                    }

                    zos.putNextEntry(ZipEntry("media"))
                    zos.write(mediaMapJson.toString().toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            }

            Result.success(totalCardsWritten)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun writeFileToZip(zos: ZipOutputStream, file: File, entryName: String) {
        zos.putNextEntry(ZipEntry(entryName))
        FileInputStream(file).use { fis ->
            fis.copyTo(zos)
        }
        zos.closeEntry()
    }

    private fun extractMediaManifest(tempDir: File): Int {
        val mediaFile = File(tempDir, "media")
        if (!mediaFile.exists()) return 0
        return try {
            val content = mediaFile.readText(Charsets.UTF_8).trim()
            if (!content.startsWith("{")) return 0
            val json = JSONObject(content)
            var count = 0
            val keys = json.keys()
            while (keys.hasNext()) {
                val numericKey = keys.next()
                val rawName = json.optString(numericKey, "")
                val safeName = File(rawName).name
                val source = File(tempDir, numericKey)
                if (safeName.isNotBlank() && source.exists() && source.isFile) {
                    val dest = File(mediaRootDir, safeName)
                    source.copyTo(dest, overwrite = true)
                    count++
                }
            }
            count
        } catch (_: Exception) {
            0
        }
    }

    private fun parseAnkiSqlite(dbFile: File): List<ParsedAnkiDeck> {
        val decksMeta = mutableMapOf<String, Pair<String, String>>() // did -> (name, desc)
        val clozeModelIds = mutableSetOf<Long>()
        val imageOcclusionModelIds = mutableSetOf<Long>()
        val modelFieldNames = mutableMapOf<Long, List<String>>()
        var collectionCrtSec = System.currentTimeMillis() / 1000L

        val db = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        db.use { sqlite ->
            // 1. Read collection metadata (decks, models, crt)
            sqlite.rawQuery("SELECT crt, decks, models FROM col LIMIT 1", null).use { cursor ->
                if (cursor.moveToFirst()) {
                    collectionCrtSec = cursor.getLong(0)
                    val decksJsonStr = cursor.getString(1) ?: "{}"
                    val modelsJsonStr = cursor.getString(2) ?: "{}"

                    try {
                        val decksJson = JSONObject(decksJsonStr)
                        val keys = decksJson.keys()
                        while (keys.hasNext()) {
                            val didKey = keys.next()
                            val obj = decksJson.optJSONObject(didKey) ?: continue
                            val rawDeckName = obj.optString("name", "Imported Deck")
                                .replace("\u001F", "::")
                                .split("::")
                                .map { it.trim() }
                                .filter { it.isNotBlank() }
                                .joinToString("::")
                                .ifBlank { "Imported Deck" }
                            val desc = cleanHtmlToPlainText(obj.optString("desc", "")).take(500)
                            decksMeta[didKey] = rawDeckName to desc
                        }
                    } catch (_: Exception) {
                    }

                    try {
                        val modelsJson = JSONObject(modelsJsonStr)
                        val keys = modelsJson.keys()
                        while (keys.hasNext()) {
                            val midKey = keys.next()
                            val midLong = midKey.toLongOrNull() ?: continue
                            val obj = modelsJson.optJSONObject(midKey) ?: continue
                            val modelName = obj.optString("name", "").lowercase()
                            if (obj.optInt("type", 0) == 1) {
                                clozeModelIds.add(midLong)
                            }
                            val fldsArr = obj.optJSONArray("flds")
                            val fldNames = mutableListOf<String>()
                            if (fldsArr != null) {
                                for (i in 0 until fldsArr.length()) {
                                    val fObj = fldsArr.optJSONObject(i)
                                    if (fObj != null) {
                                        fldNames.add(fObj.optString("name", "").trim())
                                    }
                                }
                            }
                            if (fldNames.isNotEmpty()) {
                                modelFieldNames[midLong] = fldNames
                            }
                            val hasIoFields = fldNames.any {
                                val lower = it.lowercase()
                                lower.contains("question mask") ||
                                    lower.contains("answer mask") ||
                                    lower == "occlusion"
                            }
                            if (modelName.contains("image occlusion") || modelName.startsWith("io-") || hasIoFields) {
                                imageOcclusionModelIds.add(midLong)
                            }
                        }
                    } catch (_: Exception) {
                    }
                }
            }

            // Also inspect newer Anki `decks` and `notetypes` tables if present (Anki 2.1.28+ schema v18)
            if (tableExists(sqlite, "decks")) {
                try {
                    sqlite.rawQuery("SELECT id, name FROM decks", null).use { cursor ->
                        while (cursor.moveToNext()) {
                            val did = cursor.getLong(0).toString()
                            val name = cursor.getString(1)
                                ?.replace("\u001F", "::")
                                ?.split("::")
                                ?.map { it.trim() }
                                ?.filter { it.isNotBlank() }
                                ?.joinToString("::")
                                .orEmpty()
                            if (name.isNotBlank() && !decksMeta.containsKey(did)) {
                                decksMeta[did] = name to ""
                            }
                        }
                    }
                } catch (_: Exception) {
                }
            }

            if (tableExists(sqlite, "notetypes")) {
                try {
                    sqlite.rawQuery("SELECT id, name FROM notetypes", null).use { cursor ->
                        while (cursor.moveToNext()) {
                            val mid = cursor.getLong(0)
                            val name = cursor.getString(1).orEmpty().lowercase()
                            if (name.contains("image occlusion") || name.startsWith("io-")) {
                                imageOcclusionModelIds.add(mid)
                            } else if (name.contains("cloze")) {
                                clozeModelIds.add(mid)
                            }
                        }
                    }
                } catch (_: Exception) {
                }
            }

            // 2. Read notes
            data class RawNote(
                val mid: Long,
                val fields: List<String>,
                val tags: List<String>
            )

            val notesById = mutableMapOf<Long, RawNote>()
            sqlite.rawQuery("SELECT id, mid, tags, flds FROM notes", null).use { cursor ->
                while (cursor.moveToNext()) {
                    val nid = cursor.getLong(0)
                    val mid = cursor.getLong(1)
                    val rawTags = cursor.getString(2).orEmpty()
                    val rawFlds = cursor.getString(3).orEmpty()
                    val parsedTags = rawTags
                        .trim()
                        .split(Regex("\\s+"))
                        .filter { it.isNotBlank() }
                        .take(15)
                    val fields = rawFlds.split("\u001F")
                    notesById[nid] = RawNote(mid = mid, fields = fields, tags = parsedTags)
                }
            }

            // 3. Read cards joined to notes & decks
            val cardsByDid = linkedMapOf<String, MutableList<ParsedAnkiCard>>()
            val nowMillis = System.currentTimeMillis()
            sqlite.rawQuery(
                "SELECT nid, did, ord, type, queue, due, ivl, factor, reps, lapses FROM cards",
                null
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val nid = cursor.getLong(0)
                    val did = cursor.getLong(1).toString()
                    val ord = cursor.getInt(2)
                    val type = cursor.getInt(3)
                    val queue = cursor.getInt(4)
                    val due = cursor.getLong(5)
                    val ivl = cursor.getLong(6)
                    val factor = cursor.getInt(7)
                    val reps = cursor.getLong(8)
                    val lapses = cursor.getLong(9)

                    val note = notesById[nid] ?: continue
                    val allFieldsJoined = note.fields.joinToString("\n")
                    val allMediaInNote = note.fields.flatMap { extractImgSrcs(it) }.distinct()

                    val hasBuiltinIoSyntax = ImageOcclusionHelper.containsAnkiOcclusionSyntax(allFieldsJoined)
                    val hasEnhancedIoMasks = allMediaInNote.size >= 2 && allMediaInNote.any {
                        val lower = it.lowercase()
                        lower.endsWith("-q.svg") || lower.endsWith("-q.png") || lower.contains("_q.")
                    }
                    val isImageOcclusion = imageOcclusionModelIds.contains(note.mid) ||
                        hasBuiltinIoSyntax ||
                        hasEnhancedIoMasks

                    val cleanFront: String
                    val cleanBack: String
                    val resolvedNoteType: String
                    val resolvedMedia: List<String>

                    if (isImageOcclusion) {
                        resolvedNoteType = "image_occlusion"
                        if (hasBuiltinIoSyntax) {
                            // Anki 23.10+ Built-in Image Occlusion
                            val targetOrd = ord + 1
                            val parsedIo = ImageOcclusionHelper.parseFrontPayload(
                                "[io-target:$targetOrd]\n$allFieldsJoined"
                            )
                            val nonIoTextFields = note.fields.mapNotNull { fld ->
                                if (ImageOcclusionHelper.containsAnkiOcclusionSyntax(fld)) null
                                else cleanHtmlToPlainText(fld).takeIf { it.isNotBlank() }
                            }
                            val headerText = nonIoTextFields.firstOrNull() ?: "Identify the occluded region"
                            cleanFront = ImageOcclusionHelper.encodeFrontPayload(
                                headerPrompt = headerText,
                                targetOrd = targetOrd,
                                rects = parsedIo.rects
                            ).take(3900)
                            cleanBack = nonIoTextFields.drop(1).joinToString("\n\n").take(3900)
                            resolvedMedia = allMediaInNote.take(5)
                        } else {
                            // Anki Image Occlusion Enhanced add-on (or custom IO template)
                            val fieldNames = modelFieldNames[note.mid].orEmpty()
                            fun fieldByNameOrIndex(targetName: String, fallbackIdx: Int): String {
                                val namedIdx = fieldNames.indexOfFirst { it.equals(targetName, ignoreCase = true) }
                                val idx = if (namedIdx >= 0) namedIdx else fallbackIdx
                                return note.fields.getOrElse(idx) { "" }
                            }

                            val qMaskFile = extractImgSrcs(fieldByNameOrIndex("Question Mask", 8)).firstOrNull()
                                ?: allMediaInNote.firstOrNull {
                                    val l = it.lowercase()
                                    l.endsWith("-q.svg") || l.endsWith("-q.png") || l.contains("-q.")
                                }
                            val aMaskFile = extractImgSrcs(fieldByNameOrIndex("Answer Mask", 10)).firstOrNull()
                                ?: allMediaInNote.firstOrNull {
                                    val l = it.lowercase()
                                    l.endsWith("-a.svg") || l.endsWith("-a.png") || l.contains("-a.")
                                }
                            val oMaskFile = extractImgSrcs(fieldByNameOrIndex("Original Mask", 9)).firstOrNull()
                                ?: allMediaInNote.firstOrNull {
                                    val l = it.lowercase()
                                    l.endsWith("-o.svg") || l.endsWith("-o.png")
                                }
                            val baseImageFile = extractImgSrcs(fieldByNameOrIndex("Image", 2)).firstOrNull()
                                ?: allMediaInNote.firstOrNull {
                                    it != qMaskFile && it != aMaskFile && it != oMaskFile
                                }
                                ?: allMediaInNote.firstOrNull()

                            val svgRects = ImageOcclusionHelper.parseSvgMaskFile(
                                questionSvgFile = qMaskFile?.let { resolveMediaFile(it) },
                                answerSvgFile = aMaskFile?.let { resolveMediaFile(it) }
                            )

                            val headerCandidate = cleanHtmlToPlainText(fieldByNameOrIndex("Header", 1))
                                .ifBlank {
                                    note.fields.map { cleanHtmlToPlainText(it) }
                                        .firstOrNull { it.isNotBlank() && !it.matches(Regex("^[0-9a-fA-F-]+$")) }
                                        .orEmpty()
                                }
                                .ifBlank { "Identify the occluded region" }

                            val backParts = listOf(
                                cleanHtmlToPlainText(fieldByNameOrIndex("Remarks", 4)),
                                cleanHtmlToPlainText(fieldByNameOrIndex("Footer", 3)),
                                cleanHtmlToPlainText(fieldByNameOrIndex("Sources", 5)),
                                cleanHtmlToPlainText(fieldByNameOrIndex("Extra 1", 6)),
                                cleanHtmlToPlainText(fieldByNameOrIndex("Extra 2", 7))
                            ).filter { it.isNotBlank() }.distinct()

                            cleanFront = ImageOcclusionHelper.encodeFrontPayload(
                                headerPrompt = headerCandidate,
                                targetOrd = 1,
                                rects = svgRects
                            ).take(3900)
                            cleanBack = backParts.joinToString("\n\n").take(3900)
                            resolvedMedia = listOfNotNull(baseImageFile, qMaskFile, aMaskFile).distinct()
                        }
                    } else {
                        val rawFront = note.fields.getOrElse(0) { "" }
                        val rawBack = note.fields.drop(1).filter { it.isNotBlank() }.joinToString("\n\n")
                        val isCloze = clozeModelIds.contains(note.mid) || CLOZE_REGEX.containsMatchIn(rawFront)
                        resolvedNoteType = if (isCloze) "cloze" else "basic"
                        resolvedMedia = (extractImgSrcs(rawFront) + extractImgSrcs(rawBack))
                            .distinct()
                            .take(10)

                        if (isCloze) {
                            val targetClozeIndex = ord + 1
                            cleanFront = formatClozeFront(cleanHtmlToPlainText(rawFront), targetClozeIndex)
                                .ifBlank { "Cloze Card" }
                                .take(3900)
                            val revealed = formatClozeBack(cleanHtmlToPlainText(rawFront))
                            val extra = cleanHtmlToPlainText(rawBack)
                            cleanBack = listOf(revealed, extra)
                                .filter { it.isNotBlank() }
                                .joinToString("\n\n")
                                .take(3900)
                        } else {
                            cleanFront = cleanHtmlToPlainText(rawFront).ifBlank { "(Media Card)" }.take(3900)
                            cleanBack = cleanHtmlToPlainText(rawBack).take(3900)
                        }
                    }

                    val cardState = when (type) {
                        0 -> CardState.NEW
                        1 -> CardState.LEARNING
                        2 -> CardState.REVIEW
                        3 -> CardState.RELEARNING
                        else -> CardState.NEW
                    }
                    val suspended = queue == -1
                    val ease = if (factor in 1300..5000) factor / 1000.0 else 2.5
                    val intervalDays = if (ivl > 0L) ivl else 0L
                    val dueAtMillis = when (cardState) {
                        CardState.NEW -> 0L
                        CardState.LEARNING, CardState.RELEARNING -> {
                            if (due > 1_000_000_000L) due * 1000L else nowMillis
                        }
                        CardState.REVIEW -> {
                            if (due in 0..100_000L) (collectionCrtSec + due * 86400L) * 1000L
                            else nowMillis
                        }
                    }.coerceAtLeast(0L)

                    val card = ParsedAnkiCard(
                        front = cleanFront,
                        back = cleanBack,
                        noteType = resolvedNoteType,
                        tags = note.tags,
                        mediaFiles = resolvedMedia,
                        state = cardState,
                        easeFactor = ease,
                        intervalDays = intervalDays,
                        repetitions = reps.coerceAtLeast(0L),
                        lapses = lapses.coerceAtLeast(0L),
                        dueAtMillis = dueAtMillis,
                        suspended = suspended
                    )
                    cardsByDid.getOrPut(did) { mutableListOf() }.add(card)
                }
            }

            return cardsByDid.entries.mapNotNull { (did, cards) ->
                if (cards.isEmpty()) return@mapNotNull null
                val meta = decksMeta[did]
                val rawName = meta?.first?.ifBlank { "Imported Deck" } ?: "Imported Deck"
                ParsedAnkiDeck(
                    sourceDeckId = did,
                    name = rawName.take(300),
                    description = (meta?.second ?: "").take(500),
                    cards = cards
                )
            }
        }
    }

    private fun tableExists(sqlite: SQLiteDatabase, tableName: String): Boolean {
        sqlite.rawQuery(
            "SELECT name FROM sqlite_master WHERE type='table' AND name=?",
            arrayOf(tableName)
        ).use { cursor ->
            return cursor.moveToFirst()
        }
    }

    private fun detectFormatFromUri(uri: Uri): String {
        val displayName = try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) {
            null
        } ?: uri.lastPathSegment.orEmpty()

        return if (displayName.lowercase().endsWith(".colpkg")) "colpkg" else "apkg"
    }

    private fun createAnkiSchema(sqlite: SQLiteDatabase) {
        sqlite.execSQL(
            """
            CREATE TABLE col (
                id integer primary key,
                crt integer not null,
                mod integer not null,
                scm integer not null,
                ver integer not null,
                dty integer not null,
                usn integer not null,
                ls integer not null,
                conf text not null,
                models text not null,
                decks text not null,
                dconf text not null,
                tags text not null
            )
            """.trimIndent()
        )
        sqlite.execSQL(
            """
            CREATE TABLE notes (
                id integer primary key,
                guid text not null,
                mid integer not null,
                mod integer not null,
                usn integer not null,
                tags text not null,
                flds text not null,
                sfld text not null,
                csum integer not null,
                flags integer not null,
                data text not null
            )
            """.trimIndent()
        )
        sqlite.execSQL(
            """
            CREATE TABLE cards (
                id integer primary key,
                nid integer not null,
                did integer not null,
                ord integer not null,
                mod integer not null,
                usn integer not null,
                type integer not null,
                queue integer not null,
                due integer not null,
                ivl integer not null,
                factor integer not null,
                reps integer not null,
                lapses integer not null,
                left integer not null,
                odue integer not null,
                odid integer not null,
                flags integer not null,
                data text not null
            )
            """.trimIndent()
        )
        sqlite.execSQL(
            """
            CREATE TABLE revlog (
                id integer primary key,
                cid integer not null,
                usn integer not null,
                ease integer not null,
                ivl integer not null,
                lastIvl integer not null,
                factor integer not null,
                time integer not null,
                type integer not null
            )
            """.trimIndent()
        )
        sqlite.execSQL(
            """
            CREATE TABLE graves (
                usn integer not null,
                oid integer not null,
                type integer not null
            )
            """.trimIndent()
        )
    }

    private fun buildDefaultConfJson(): JSONObject = JSONObject().apply {
        put("nextPos", 1)
        put("estTimes", true)
        put("activeDecks", JSONArray(listOf(1)))
        put("sortType", "noteFld")
        put("timeLim", 0)
        put("sortBackwards", false)
        put("addToCur", true)
        put("curDeck", 1)
        put("newBury", true)
        put("newSpread", 0)
        put("dueCounts", true)
        put("curModel", "1607392319001")
        put("collapseTime", 1200)
    }

    private fun buildDefaultDeckConfJson(): JSONObject = JSONObject().apply {
        put(
            "1",
            JSONObject().apply {
                put("id", 1)
                put("name", "Default")
                put("replayq", true)
                put("lapse", JSONObject().apply {
                    put("delays", JSONArray(listOf(10)))
                    put("mult", 0.5)
                    put("minInt", 1)
                    put("leechFails", 8)
                    put("leechAction", 0)
                })
                put("rev", JSONObject().apply {
                    put("perDay", 200)
                    put("ease4", 1.3)
                    put("fuzz", 0.05)
                    put("minSpace", 1)
                    put("ivlFct", 1.0)
                    put("maxIvl", 36500)
                })
                put("new", JSONObject().apply {
                    put("perDay", 20)
                    put("delays", JSONArray(listOf(1, 10)))
                    put("ints", JSONArray(listOf(1, 4, 7)))
                    put("initialFactor", 2500)
                    put("order", 1)
                })
                put("timer", 0)
                put("maxTaken", 60)
                put("usn", 0)
                put("autoplay", true)
            }
        )
    }

    private fun buildDefaultAnkiModelsJson(
        basicId: Long,
        clozeId: Long,
        imageOcclusionId: Long,
        nowSec: Long
    ): JSONObject {
        fun fieldJson(name: String, ord: Int) = JSONObject().apply {
            put("name", name)
            put("ord", ord)
            put("sticky", false)
            put("rtl", false)
            put("font", "Arial")
            put("size", 20)
            put("media", JSONArray())
        }

        val basicModel = JSONObject().apply {
            put("id", basicId)
            put("name", "Basic")
            put("type", 0)
            put("mod", nowSec)
            put("usn", -1)
            put("sortf", 0)
            put("did", 1)
            put("css", ".card { font-family: sans-serif; font-size: 20px; text-align: center; }")
            put("flds", JSONArray().apply {
                put(fieldJson("Front", 0))
                put(fieldJson("Back", 1))
            })
            put("tmpls", JSONArray().apply {
                put(JSONObject().apply {
                    put("name", "Card 1")
                    put("ord", 0)
                    put("qfmt", "{{Front}}")
                    put("afmt", "{{FrontSide}}<hr id=answer>{{Back}}")
                })
            })
        }

        val clozeModel = JSONObject().apply {
            put("id", clozeId)
            put("name", "Cloze")
            put("type", 1)
            put("mod", nowSec)
            put("usn", -1)
            put("sortf", 0)
            put("did", 1)
            put("css", ".card { font-family: sans-serif; font-size: 20px; text-align: center; } .cloze { font-weight: bold; color: #356A9E; }")
            put("flds", JSONArray().apply {
                put(fieldJson("Text", 0))
                put(fieldJson("Extra", 1))
            })
            put("tmpls", JSONArray().apply {
                put(JSONObject().apply {
                    put("name", "Cloze")
                    put("ord", 0)
                    put("qfmt", "{{cloze:Text}}")
                    put("afmt", "{{cloze:Text}}<br>{{Extra}}")
                })
            })
        }

        val imageOcclusionModel = JSONObject().apply {
            put("id", imageOcclusionId)
            put("name", "Image Occlusion")
            put("type", 1)
            put("mod", nowSec)
            put("usn", -1)
            put("sortf", 0)
            put("did", 1)
            put("css", ".card { font-family: sans-serif; font-size: 20px; text-align: center; }")
            put("flds", JSONArray().apply {
                put(fieldJson("Occlusion", 0))
                put(fieldJson("Image", 1))
                put(fieldJson("Header", 2))
                put(fieldJson("Back Extra", 3))
            })
            put("tmpls", JSONArray().apply {
                put(JSONObject().apply {
                    put("name", "Image Occlusion")
                    put("ord", 0)
                    put("qfmt", "{{Header}}<br>{{cloze:Occlusion}}<br>{{Image}}")
                    put("afmt", "{{Header}}<br>{{cloze:Occlusion}}<br>{{Image}}<br>{{Back Extra}}")
                })
            })
        }

        return JSONObject().apply {
            put(basicId.toString(), basicModel)
            put(clozeId.toString(), clozeModel)
            put(imageOcclusionId.toString(), imageOcclusionModel)
        }
    }

    companion object {
        private val IMG_SRC_REGEX = Regex("""<img[^>]+src\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        private val CLOZE_REGEX = Regex("""\{\{c(\d+)::([^}:]+)(?:::([^}]+))?\}\}""")
        private val SOUND_REGEX = Regex("""\[sound:[^\]]+\]""")
        private val STYLE_SCRIPT_REGEX = Regex("""<(style|script)[^>]*>.*?</\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        private val BLOCK_TAG_REGEX = Regex("""<(br|div|p|li|tr|h[1-6])[^>]*/?>""", RegexOption.IGNORE_CASE)
        private val ANY_TAG_REGEX = Regex("""<[^>]+>""")

        fun extractImgSrcs(html: String): List<String> =
            IMG_SRC_REGEX.findAll(html).map { File(it.groupValues[1]).name }.filter { it.isNotBlank() }.toList()

        fun formatClozeFront(text: String, targetIndex: Int = 1): String =
            CLOZE_REGEX.replace(text) { match ->
                val idx = match.groupValues[1].toIntOrNull() ?: 1
                val answer = match.groupValues[2]
                val hint = match.groupValues.getOrElse(3) { "" }
                if (idx == targetIndex) {
                    if (hint.isNotBlank()) "[ $hint ]" else "[ ... ]"
                } else {
                    answer
                }
            }

        fun formatClozeBack(text: String): String =
            CLOZE_REGEX.replace(text) { match ->
                "【${match.groupValues[2]}】"
            }

        fun cleanHtmlToPlainText(raw: String): String {
            if (raw.isBlank()) return ""
            return raw
                .replace(STYLE_SCRIPT_REGEX, "")
                .replace(SOUND_REGEX, "")
                .replace(BLOCK_TAG_REGEX, "\n")
                .replace(ANY_TAG_REGEX, "")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace(Regex("\n{3,}"), "\n\n")
                .trim()
        }
    }
}
