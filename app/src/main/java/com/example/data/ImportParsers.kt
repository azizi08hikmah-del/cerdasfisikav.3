package com.example.data

import android.content.Context
import android.net.Uri

data class ParsedStudentInput(
    val nis: String,
    val fullName: String,
    val gender: String,
    val classLevel: ClassLevel,
    val classRoom: String,
    val email: String = "",
)

data class ParsedMaterialInput(
    val classLevel: ClassLevel,
    val chapterTitle: String,
    val subChapterTitle: String,
    val summary: String = "",
    val contentBody: String = "",
    val formula: String = "",
    val imageUri: String = "",
    val videoUri: String = "",
    val simulationUrl: String = "",
    val estimatedMinutes: Int = 8,
)

data class ParsedQuestionInput(
    val classLevel: ClassLevel,
    val chapterId: String,
    val subChapterId: String,
    val questionType: QuestionType,
    val difficultyLevel: DifficultyLevel,
    val points: Int,
    val prompt: String,
    val options: List<String>,
    val correctIndices: List<Int>,
    val imageUri: String = "",
    val hint: String = "",
    val explanation: String = "",
)

data class ParseBatchResult<T>(
    val items: List<T>,
    val warnings: List<String>
)

object ImportParsers {

    const val QUESTION_COPY_PASTE_FORMAT_GUIDE =
        "Format per baris (pemisah ; atau Tab Excel):\n" +
            "Jenis Soal;Soal;Option A;Option B;Option C;Option D;Option E;Skor;Kunci;Gambar;Pembahasan\n\n" +
            "• Jenis Soal: PILIHAN_GANDA (atau PG), KOMPLEKS (atau PGK), BENAR_SALAH (atau BS)\n" +
            "• Kunci: A / B / C / D / E (PG), A,C,E (Kompleks 2–3 kunci), Benar / Salah (B/S)\n" +
            "• Rumus LaTeX/KaTeX: apit dengan \$...\$ atau \$\$...\$\$, mis. \$E_k = \\frac{1}{2}mv^2\$\n" +
            "• Kolom Gambar & Pembahasan bersifat opsional."

    val QUESTION_COPY_PASTE_EXAMPLE = listOf(
        "PILIHAN_GANDA;Sebuah benda bermassa \$4\\text{ kg}\$ bergerak dengan laju \$5\\text{ m/s}\$. Hitung energi kinetiknya dengan \$E_k = \\frac{1}{2}mv^2\$!;10 J;25 J;50 J;100 J;200 J;10;C;;\$E_k = \\frac{1}{2}(4)(5^2) = 50\\text{ J}\$",
        "KOMPLEKS;Pilih 2 pernyataan benar tentang hukum gerak Newton dan gaya \$\\vec{F} = m\\vec{a}\$:;Percepatan berbanding lurus dengan gaya;Massa memengaruhi percepatan;Satuan gaya adalah Joule;Gaya aksi-reaksi bekerja pada benda sama;Dimensi gaya [M][L][T]^{-2};20;A,B;;Hukum II Newton menyatakan \$a = \\frac{\\Sigma F}{m}\$",
        "BENAR_SALAH;Pada gerak jatuh bebas berlaku \$v_t = \\sqrt{2gh}\$ bila kecepatan awal nol.;Benar;Salah;;;;10;Benar;;Kecepatan jatuh bebas tidak bergantung massa benda."
    ).joinToString("\n")

    val QUESTION_TEMPLATE_CSV: String = buildString {
        append("\uFEFF")
        appendLine("Jenis Soal;Soal;Option A;Option B;Option C;Option D;Option E;Skor;Kunci;Gambar;Pembahasan")
        appendLine("\"PILIHAN_GANDA\";\"Gaya gravitasi Newton dirumuskan \$F = G\\frac{m_1 m_2}{r^2}\$. Jika jarak menjadi \$2r\$, gaya menjadi...\";\"\$4F\$\";\"\$2F\$\";\"\$\\frac{1}{2}F\$\";\"\$\\frac{1}{4}F\$\";\"\$\\frac{1}{8}F\$\";\"20\";\"D\";\"\";\"Gaya berbanding terbalik dengan \$r^2\$.\"")
        appendLine("\"KOMPLEKS\";\"Pilih 2 rumus daya listrik yang benar:\";\"\$P = V \\cdot I\$\";\"\$P = I^2 R\$\";\"\$P = I \\cdot R\$\";\"\$P = \\frac{V}{R}\$\";\"\$P = V^2 R\$\";\"25\";\"A,B\";\"\";\"Daya listrik adalah \$P = VI = I^2R = \\frac{V^2}{R}\$.\"")
        appendLine("\"BENAR_SALAH\";\"Periode bandul sederhana dirumuskan \$T = 2\\pi\\sqrt{\\frac{L}{g}}\$.\";\"Benar\";\"Salah\";\"\";\"\";\"\";\"10\";\"Benar\";\"\";\"Periode bandul bergantung pada panjang tali L dan gravitasi g.\"")
    }

    val QUESTION_TEMPLATE_TSV: String = listOf(
        "Jenis Soal\tSoal\tOption A\tOption B\tOption C\tOption D\tOption E\tSkor\tKunci\tGambar\tPembahasan",
        "PILIHAN_GANDA\tGaya gravitasi dirumuskan \$F = G\\frac{m_1 m_2}{r^2}\$. Jika jarak 2r, gaya menjadi...\t\$4F\$\t\$2F\$\t\$\\frac{1}{2}F\$\t\$\\frac{1}{4}F\$\t\$\\frac{1}{8}F\$\t20\tD\t\tGaya berbanding terbalik dengan kuadrat jarak.",
        "KOMPLEKS\tPilih 2 rumus daya listrik yang tepat:\t\$P = V \\cdot I\$\t\$P = I^2 R\$\t\$P = I \\cdot R\$\t\$P = \\frac{V}{R}\$\t\$P = V^2 R\$\t25\tA,B\t\t\$P = VI = I^2R\$",
        "BENAR_SALAH\tPeriode bandul sederhana dirumuskan \$T = 2\\pi\\sqrt{\\frac{L}{g}}\$.\tBenar\tSalah\t\t\t\t10\tBenar\t\tBergantung panjang tali L dan percepatan gravitasi g."
    ).joinToString("\n")

    val MATERIAL_COPY_PASTE_EXAMPLE = listOf(
        "Bab 4: Momentum & Impuls;Hukum Kekekalan Momentum;Momentum total sistem sebelum dan sesudah tumbukan tetap jika gaya luar nol.;Pada tumbukan dua benda berlaku kekekalan momentum linear.;m_1 v_1 + m_2 v_2 = m_1 v_1' + m_2 v_2';;;",
        "Bab 5: Getaran Harmonis;Periode Bandul & Pegas;Menentukan periode osilasi harmonik sederhana.;;;T = 2\\pi\\sqrt{\\frac{m}{k}};;;"
    ).joinToString("\n")

    val MATERIAL_TEMPLATE_CSV: String = buildString {
        append("\uFEFF")
        appendLine("Tingkat;Judul Bab;Sub Bab;Ringkasan;Isi Materi;Rumus LaTeX;URL Gambar;URL Video;Link Simulasi")
        appendLine("\"X\";\"Bab 4: Momentum & Impuls\";\"Hukum Kekekalan Momentum\";\"Jumlah momentum awal sama dengan momentum akhir.\";\"Berlaku pada sistem terisolasi tanpa gaya eksternal.\";\"m_1 v_1 + m_2 v_2 = m_1 v_1' + m_2 v_2'\";\"\";\"\";\"\"")
        appendLine("\"XI\";\"Bab 4: Termodinamika\";\"Hukum I Termodinamika\";\"\";\"\";\"\\Delta U = Q - W\";\"\";\"\";\"\"")
    }

    fun readTextFromUri(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText().removePrefix("\uFEFF")
            }
        } catch (_: Exception) {
            null
        }
    }

    fun writeTextToUri(context: Context, uri: Uri, content: String): Boolean {
        return try {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                it.write(content)
            } ?: return false
            true
        } catch (_: Exception) {
            false
        }
    }

    fun parseStudentsText(rawText: String): ParseBatchResult<ParsedStudentInput> {
        val lines = rawText.removePrefix("\uFEFF").lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return ParseBatchResult(emptyList(), emptyList())

        val items = mutableListOf<ParsedStudentInput>()
        val warnings = mutableListOf<String>()

        lines.forEachIndexed { index, line ->
            val cols = splitDelimitedLine(line)
            if (index == 0 && looksLikeStudentHeader(cols)) return@forEachIndexed
            if (cols.size < 4) {
                warnings.add("Baris ${index + 1}: kolom kurang dari 4 (butuh NIS, Nama, L/P, Kelas, Tingkat).")
                return@forEachIndexed
            }

            val rawNis = cols[0].trim()
            val fullName = cols[1].trim().take(80)
            val gender = normalizeGender(cols[2])

            val col3 = cols.getOrNull(3).orEmpty().trim()
            val col4 = cols.getOrNull(4).orEmpty().trim()
            val (classRoom, classLevel) = resolveRoomAndLevel(col3, col4)
            val email = cols.getOrNull(5).orEmpty().trim().take(120)

            if (rawNis.isEmpty() || fullName.isEmpty() || classRoom.isEmpty()) {
                warnings.add("Baris ${index + 1}: NIS, Nama, atau Kelas kosong.")
                return@forEachIndexed
            }
            if (!AccessPolicy.isValidStudentNis(rawNis)) {
                warnings.add("Baris ${index + 1}: NIS '$rawNis' harus berupa angka maksimal ${AccessPolicy.MAX_STUDENT_NIS_DIGITS} digit.")
                return@forEachIndexed
            }
            val nis = rawNis

            items.add(
                ParsedStudentInput(
                    nis = nis,
                    fullName = fullName,
                    gender = gender,
                    classLevel = classLevel,
                    classRoom = classRoom,
                    email = email
                )
            )
        }
        return ParseBatchResult(items, warnings)
    }

    fun parseMaterialsText(
        rawText: String,
        defaultClassLevel: ClassLevel
    ): ParseBatchResult<ParsedMaterialInput> {
        val lines = rawText.removePrefix("\uFEFF").lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return ParseBatchResult(emptyList(), emptyList())

        val items = mutableListOf<ParsedMaterialInput>()
        val warnings = mutableListOf<String>()

        lines.forEachIndexed { index, line ->
            val cols = splitDelimitedLine(line)
            if (index == 0 && looksLikeMaterialHeader(cols)) return@forEachIndexed
            if (cols.size < 2) {
                warnings.add("Baris ${index + 1}: minimal wajib berisi Judul Bab dan Sub Bab.")
                return@forEachIndexed
            }

            val firstAsLevel = parseClassLevelOrNull(cols[0])
            val offset = if (firstAsLevel != null && cols.size >= 3) 1 else 0
            val level = firstAsLevel?.takeIf { offset == 1 } ?: defaultClassLevel

            val rawChapter = cols.getOrNull(offset).orEmpty().trim()
            val chapterTitle = CurriculumCatalog.normalizeImportedChapterTitle(rawChapter, fallbackNumber = 1)
            val subChapterTitle = cols.getOrNull(offset + 1).orEmpty().trim().take(120)
            if (chapterTitle.isEmpty() || subChapterTitle.isEmpty()) {
                warnings.add("Baris ${index + 1}: Judul Bab dan Sub Bab wajib diisi.")
                return@forEachIndexed
            }

            items.add(
                ParsedMaterialInput(
                    classLevel = level,
                    chapterTitle = chapterTitle,
                    subChapterTitle = subChapterTitle,
                    summary = cols.getOrNull(offset + 2).orEmpty().trim().take(1000),
                    contentBody = cols.getOrNull(offset + 3).orEmpty().trim().take(4000),
                    formula = cols.getOrNull(offset + 4).orEmpty().trim().take(300),
                    imageUri = cols.getOrNull(offset + 5).orEmpty().trim().take(500),
                    videoUri = cols.getOrNull(offset + 6).orEmpty().trim().take(500),
                    simulationUrl = cols.getOrNull(offset + 7).orEmpty().trim().take(500),
                    estimatedMinutes = 8
                )
            )
        }
        return ParseBatchResult(items, warnings)
    }

    fun parseQuestionsText(
        rawText: String,
        defaultClassLevel: ClassLevel,
        defaultChapterId: String? = null,
        defaultSubChapterId: String? = null
    ): ParseBatchResult<ParsedQuestionInput> {
        val lines = rawText.removePrefix("\uFEFF").lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return ParseBatchResult(emptyList(), emptyList())

        val items = mutableListOf<ParsedQuestionInput>()
        val warnings = mutableListOf<String>()
        val defaultSubChap = defaultSubChapterId?.takeIf { it.isNotBlank() }
            ?: CurriculumCatalog.subChapters.firstOrNull { it.classLevel == defaultClassLevel }?.id
            ?: "x_1_1"
        val defaultChap = defaultChapterId?.takeIf { it.isNotBlank() }
            ?: CurriculumCatalog.chaptersForClass(defaultClassLevel).firstOrNull()?.id
            ?: "x_bab1"

        lines.forEachIndexed { index, line ->
            val cols = splitDelimitedLine(line)
            if (index == 0 && looksLikeQuestionHeader(cols)) return@forEachIndexed
            if (cols.size < 4) {
                warnings.add("Baris ${index + 1}: format terlalu pendek (butuh Jenis, Soal, Opsi, Skor, Kunci).")
                return@forEachIndexed
            }

            val questionType = parseQuestionType(cols[0])
            val prompt = cols[1].trim().take(600)
            if (prompt.isEmpty()) {
                warnings.add("Baris ${index + 1}: teks soal kosong.")
                return@forEachIndexed
            }

            val options: List<String>
            val scoreIdx: Int
            val keyIdx: Int
            val imageIdx: Int
            val expIdx: Int

            if (questionType == QuestionType.BENAR_SALAH && cols.size < 8) {
                options = listOf("Benar", "Salah")
                if (cols.size >= 6 && (cols[2].equals("benar", true) || cols[3].equals("salah", true))) {
                    scoreIdx = 4
                    keyIdx = 5
                    imageIdx = 6
                    expIdx = 7
                } else {
                    scoreIdx = 2
                    keyIdx = 3
                    imageIdx = 4
                    expIdx = 5
                }
            } else {
                val rawOptions = (2..6).map { idx -> cols.getOrNull(idx).orEmpty().trim() }.filter { it.isNotEmpty() }
                options = if (questionType == QuestionType.BENAR_SALAH && rawOptions.size < 2) {
                    listOf("Benar", "Salah")
                } else {
                    rawOptions.take(5)
                }
                scoreIdx = 7
                keyIdx = 8
                imageIdx = 9
                expIdx = 10
            }

            if (options.size < 2) {
                warnings.add("Baris ${index + 1}: minimal butuh 2 opsi jawaban.")
                return@forEachIndexed
            }

            val points = cols.getOrNull(scoreIdx)?.trim()?.toIntOrNull()?.coerceIn(5, 100) ?: 10
            val difficulty = when {
                points <= 15 -> DifficultyLevel.MUDAH
                points <= 25 -> DifficultyLevel.SEDANG
                else -> DifficultyLevel.SULIT
            }

            val rawKey = cols.getOrNull(keyIdx).orEmpty().trim()
            val correctIndices = parseAnswerKeys(rawKey, questionType, options.size)
            if (correctIndices.isEmpty()) {
                warnings.add("Baris ${index + 1}: kunci jawaban '$rawKey' tidak valid.")
                return@forEachIndexed
            }
            if (questionType == QuestionType.KOMPLEKS && correctIndices.size !in 2..3) {
                warnings.add("Baris ${index + 1}: PG Kompleks butuh 2–3 kunci jawaban (misal: A,C).")
                return@forEachIndexed
            }

            val imageUri = cols.getOrNull(imageIdx).orEmpty().trim().take(500)
            val explanation = cols.getOrNull(expIdx).orEmpty().trim().take(800)

            items.add(
                ParsedQuestionInput(
                    classLevel = defaultClassLevel,
                    chapterId = defaultChap,
                    subChapterId = defaultSubChap,
                    questionType = questionType,
                    difficultyLevel = difficulty,
                    points = points,
                    prompt = prompt,
                    options = options,
                    correctIndices = correctIndices,
                    imageUri = imageUri,
                    hint = "",
                    explanation = explanation
                )
            )
        }

        return ParseBatchResult(items, warnings)
    }

    private fun looksLikeStudentHeader(cols: List<String>): Boolean {
        val c0 = cols.getOrNull(0)?.lowercase().orEmpty()
        val c1 = cols.getOrNull(1)?.lowercase().orEmpty()
        return c0.contains("nis") || (c0 == "no" && c1.contains("nis")) || c1.contains("nama")
    }

    private fun looksLikeMaterialHeader(cols: List<String>): Boolean {
        val c0 = cols.getOrNull(0)?.lowercase().orEmpty()
        val c1 = cols.getOrNull(1)?.lowercase().orEmpty()
        return c0.contains("judul bab") || c0.contains("tingkat") || c1.contains("judul bab") || c1.contains("sub bab")
    }

    private fun looksLikeQuestionHeader(cols: List<String>): Boolean {
        val c0 = cols.getOrNull(0)?.lowercase().orEmpty()
        val c1 = cols.getOrNull(1)?.lowercase().orEmpty()
        return c0.contains("jenis") || c1.contains("soal") || c1.contains("pertanyaan")
    }

    private fun normalizeGender(raw: String): String {
        val clean = raw.trim().lowercase()
        return if (clean.startsWith("p") || clean.startsWith("w") || clean.startsWith("f")) "P" else "L"
    }

    private fun resolveRoomAndLevel(col3: String, col4: String): Pair<String, ClassLevel> {
        val lvlFrom4 = parseClassLevelOrNull(col4)
        val lvlFrom3 = parseClassLevelOrNull(col3)
        return when {
            lvlFrom4 != null -> col3.ifBlank { "${lvlFrom4.code} IPA 1" }.take(30) to lvlFrom4
            col4.isBlank() && lvlFrom3 != null -> col3.ifBlank { "${lvlFrom3.code} IPA 1" }.take(30) to lvlFrom3
            lvlFrom3 != null && col4.isNotBlank() -> col4.take(30) to lvlFrom3
            else -> {
                val inferred = inferClassLevelFromText(col3)
                col3.take(30) to inferred
            }
        }
    }

    private fun parseClassLevelOrNull(raw: String): ClassLevel? {
        val cleaned = raw.trim().uppercase()
            .removePrefix("KELAS ")
            .removePrefix("TINGKAT ")
            .trim()
        return when (cleaned) {
            "X", "10" -> ClassLevel.X
            "XI", "11" -> ClassLevel.XI
            "XII", "12" -> ClassLevel.XII
            else -> null
        }
    }

    private fun inferClassLevelFromText(text: String): ClassLevel {
        val up = text.uppercase()
        return when {
            up.startsWith("XII") || up.contains("12") -> ClassLevel.XII
            up.startsWith("XI") || up.contains("11") -> ClassLevel.XI
            else -> ClassLevel.X
        }
    }

    private fun parseQuestionType(raw: String): QuestionType {
        val up = raw.trim().uppercase()
        return when {
            up.contains("KOMPLEKS") || up == "PGK" || up == "MULTI" -> QuestionType.KOMPLEKS
            up.contains("BENAR") || up.contains("SALAH") || up == "BS" || up == "B/S" -> QuestionType.BENAR_SALAH
            else -> QuestionType.PILIHAN_GANDA
        }
    }

    private fun parseAnswerKeys(raw: String, type: QuestionType, optionCount: Int): List<Int> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (type == QuestionType.BENAR_SALAH) {
            val low = trimmed.lowercase()
            return when {
                low == "benar" || low == "true" || low == "b" || low == "a" || low == "1" -> listOf(0)
                low == "salah" || low == "false" || low == "s" || low == "2" -> listOf(1)
                else -> emptyList()
            }
        }

        val tokens = trimmed
            .uppercase()
            .split(',', ';', '|', ' ', '/')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val indices = mutableListOf<Int>()
        for (tok in tokens) {
            if (tok.length > 1 && tok.all { it in 'A'..'E' }) {
                for (ch in tok) {
                    val idx = ch - 'A'
                    if (idx in 0 until optionCount) indices.add(idx)
                }
            } else {
                val single = when (tok) {
                    "A", "1" -> 0
                    "B", "2" -> 1
                    "C", "3" -> 2
                    "D", "4" -> 3
                    "E", "5" -> 4
                    else -> tok.firstOrNull()?.let { ch -> if (ch in 'A'..'E') ch - 'A' else -1 } ?: -1
                }
                if (single in 0 until optionCount) indices.add(single)
            }
        }
        val distinct = indices.distinct().take(3)
        return if (type == QuestionType.PILIHAN_GANDA) distinct.take(1) else distinct
    }

    private fun splitDelimitedLine(line: String): List<String> {
        val delimiter = detectDelimiter(line)
        val cells = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes && !(delimiter != '\t' && i > 0 && line[i - 1] == '\\') -> {
                    cells.add(sb.toString().trim())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
            i++
        }
        cells.add(sb.toString().trim())
        return cells
    }

    private fun detectDelimiter(line: String): Char {
        var inQuotes = false
        var hasTab = false
        var hasSemi = false
        var hasPipe = false
        for (i in line.indices) {
            val ch = line[i]
            if (ch == '"') {
                inQuotes = !inQuotes
            } else if (!inQuotes) {
                when {
                    ch == '\t' -> hasTab = true
                    ch == ';' && (i == 0 || line[i - 1] != '\\') -> hasSemi = true
                    ch == '|' -> hasPipe = true
                }
            }
        }
        return when {
            hasTab -> '\t'
            hasSemi -> ';'
            hasPipe -> '|'
            else -> ','
        }
    }
}
