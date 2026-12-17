package com.example

import com.example.data.AccessPolicy
import com.example.data.AppThemePreference
import com.example.data.ClassLevel
import com.example.data.ClassUlanganPolicy
import com.example.data.ClassUlanganPolicyCodec
import com.example.data.ClientReportCodec
import com.example.data.ClientStudentReportDoc
import com.example.data.ClientSyncSettings
import com.example.data.ClientSyncSettingsCodec
import com.example.data.CurriculumCatalog
import com.example.data.DifficultyLevel
import com.example.data.ImportParsers
import com.example.data.PhysicsMaterialDoc
import com.example.data.PhysicsQuestionDoc
import com.example.data.QuestionBank
import com.example.data.QuestionType
import com.example.data.QuizExamConfig
import com.example.data.StudentAccessMode
import com.example.data.StudentSession
import com.example.data.SyncBundle
import com.example.data.SyncBundleCodec
import com.example.data.SyncedConfigEntity
import com.example.data.SyncedMaterialEntity
import com.example.data.SyncedQuestionEntity
import com.example.data.SyncedStudentEntity
import com.example.data.UlanganAvailabilityMode
import com.example.data.UlanganTargetMode
import com.example.data.QuestionOptionCodec
import com.example.data.decodeStringMap
import com.example.data.encodeLongList
import com.example.data.encodeStringList
import com.example.data.encodeStringMap
import com.example.sync.ClassScopedMediaCache
import com.example.sync.DriveMediaFolder
import com.example.sync.GoogleDriveMediaManager
import com.example.sync.LocalSyncClient
import com.example.ui.ClientReportGroupKey
import com.example.ui.components.LatexEngine
import com.example.ui.components.LatexNode
import com.example.ui.components.LatexSegment
import com.example.ui.groupAndSortClientReports
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun latexSplitSegments_handlesInlineDisplayAndEscapedDollars() {
        val text = "Harga \\\$10 dan energi \$E_k = \\frac{1}{2}mv^2\$ serta \$\$F = m \\cdot a\$\$"
        val segments = LatexEngine.splitSegments(text)
        assertEquals(4, segments.size)
        assertEquals(LatexSegment.Plain("Harga \$10 dan energi "), segments[0])
        assertEquals(LatexSegment.InlineMath("E_k = \\frac{1}{2}mv^2"), segments[1])
        assertEquals(LatexSegment.Plain(" serta "), segments[2])
        assertEquals(LatexSegment.DisplayMath("F = m \\cdot a"), segments[3])
    }

    @Test
    fun latexSplitSegments_handlesParenAndBracketDelimitersAndUnwrappedFormula() {
        val mixed = "Gaya \\(F = kx\\) dan periode \\[T = 2\\pi\\sqrt{\\frac{m}{k}}\\]"
        val segments = LatexEngine.splitSegments(mixed)
        assertEquals(4, segments.size)
        assertEquals(LatexSegment.InlineMath("F = kx"), segments[1])
        assertEquals(LatexSegment.DisplayMath("T = 2\\pi\\sqrt{\\frac{m}{k}}"), segments[3])

        val unwrapped = LatexEngine.splitSegments("v_t = \\sqrt{2gh}", treatUnwrappedLatexAsMath = true)
        assertEquals(1, unwrapped.size)
        assertEquals(LatexSegment.DisplayMath("v_t = \\sqrt{2gh}"), unwrapped[0])
    }

    @Test
    fun latexParse_rendersFractionsRootsScriptsSymbolsAndHandlesMalformedBraces() {
        val fracAst = LatexEngine.parseLatex("\\frac{1}{2}mv^2")
        assertTrue(fracAst is LatexNode.RowNode)
        val readableFrac = LatexEngine.toReadableString(fracAst)
        assertEquals("(1)/(2)mv^2", readableFrac)

        val physicsAst = LatexEngine.parseLatex("\\Delta \\Phi = 6{,}67 \\times 10^{-11} \\sqrt[3]{a_{maks}}")
        val readablePhysics = LatexEngine.toReadableString(physicsAst)
        assertTrue(readablePhysics.contains("Δ"))
        assertTrue(readablePhysics.contains("Φ"))
        assertTrue(readablePhysics.contains("6,67 × 10^-11"))
        assertTrue(readablePhysics.contains("^3√(a_maks)"))

        // Deeply nested / unclosed braces must not crash
        val deeplyNested = "{".repeat(40) + "x"
        val safeAst = LatexEngine.parseLatex(deeplyNested)
        assertFalse(LatexEngine.toReadableString(safeAst).isBlank())
    }

    @Test
    fun importParsers_parsesQuestionsWithLatexSpacingAndCommas() {
        val raw = listOf(
            "Jenis Soal;Soal;Option A;Option B;Option C;Option D;Option E;Skor;Kunci;Gambar;Pembahasan",
            ImportParsers.QUESTION_COPY_PASTE_EXAMPLE
        ).joinToString("\n")

        val result = ImportParsers.parseQuestionsText(raw, ClassLevel.X)
        assertEquals(0, result.warnings.size)
        assertEquals(3, result.items.size)

        val pg = result.items[0]
        assertEquals(QuestionType.PILIHAN_GANDA, pg.questionType)
        assertEquals(listOf(2), pg.correctIndices)
        assertEquals(10, pg.points)
        assertEquals(DifficultyLevel.MUDAH, pg.difficultyLevel)
        assertTrue(pg.prompt.contains("\\frac{1}{2}mv^2"))

        val pgk = result.items[1]
        assertEquals(QuestionType.KOMPLEKS, pgk.questionType)
        assertEquals(listOf(0, 1), pgk.correctIndices)
        assertEquals(20, pgk.points)
        assertEquals(DifficultyLevel.SEDANG, pgk.difficultyLevel)

        val bs = result.items[2]
        assertEquals(QuestionType.BENAR_SALAH, bs.questionType)
        assertEquals(listOf(0), bs.correctIndices)
    }

    @Test
    fun importParsers_ignoresEscapedLatexSemicolonInSemicolonDelimitedQuestion() {
        val line = "PILIHAN_GANDA;Hitung \$a \\; = \\; \\frac{F}{m}\$ jika F=10 N;1 m/s^2;2 m/s^2;5 m/s^2;10 m/s^2;20 m/s^2;30;C;;Gunakan \$a = F/m\$"
        val result = ImportParsers.parseQuestionsText(line, ClassLevel.XI)
        assertEquals(0, result.warnings.size)
        assertEquals(1, result.items.size)
        assertTrue(result.items[0].prompt.contains("\\;"))
        assertEquals(30, result.items[0].points)
        assertEquals(DifficultyLevel.SULIT, result.items[0].difficultyLevel)
        assertEquals(listOf(2), result.items[0].correctIndices)
    }

    @Test
    fun importParsers_parsesTemplatesCsvAndTsv() {
        val csvParsed = ImportParsers.parseQuestionsText(ImportParsers.QUESTION_TEMPLATE_CSV, ClassLevel.XI)
        assertEquals(0, csvParsed.warnings.size)
        assertEquals(3, csvParsed.items.size)

        val tsvParsed = ImportParsers.parseQuestionsText(ImportParsers.QUESTION_TEMPLATE_TSV, ClassLevel.XII)
        assertEquals(0, tsvParsed.warnings.size)
        assertEquals(3, tsvParsed.items.size)
    }

    @Test
    fun importParsers_parsesMaterialsWithOptionalFieldsAndTingkatColumn() {
        val matCsv = ImportParsers.parseMaterialsText(ImportParsers.MATERIAL_TEMPLATE_CSV, ClassLevel.X)
        assertEquals(0, matCsv.warnings.size)
        assertEquals(2, matCsv.items.size)
        assertEquals(ClassLevel.X, matCsv.items[0].classLevel)
        assertEquals("Bab 4: Momentum & Impuls", matCsv.items[0].chapterTitle)
        assertEquals(ClassLevel.XI, matCsv.items[1].classLevel)
        assertEquals("", matCsv.items[1].summary)
        assertEquals("\\Delta U = Q - W", matCsv.items[1].formula)

        val matCopy = ImportParsers.parseMaterialsText(ImportParsers.MATERIAL_COPY_PASTE_EXAMPLE, ClassLevel.XII)
        assertEquals(0, matCopy.warnings.size)
        assertEquals(2, matCopy.items.size)
        assertEquals(ClassLevel.XII, matCopy.items[0].classLevel)
    }

    @Test
    fun importParsers_parsesStudentsGenderKelasAndTingkat() {
        val raw = """
            NIS;Nama;Jenis Kelamin;Kelas;Tingkat
            10291;Ahmad Azizi;L;XI IPA 1;XI
            10292;Siti Rahma;P;XII MIPA 2;12
        """.trimIndent()
        val parsed = ImportParsers.parseStudentsText(raw)
        assertEquals(0, parsed.warnings.size)
        assertEquals(2, parsed.items.size)
        assertEquals("L", parsed.items[0].gender)
        assertEquals("XI IPA 1", parsed.items[0].classRoom)
        assertEquals(ClassLevel.XI, parsed.items[0].classLevel)
        assertEquals("P", parsed.items[1].gender)
        assertEquals(ClassLevel.XII, parsed.items[1].classLevel)
    }

    @Test
    fun accessPolicy_enforcesTamuAndSiswaAktifAndAdminRules() {
        val subs = CurriculumCatalog.subChapters
        val bab1X = subs.first { it.chapterId == "x_bab1" }
        val bab2X = subs.first { it.chapterId == "x_bab2" }
        val bab1XI = subs.first { it.chapterId == "xi_bab1" }
        val bab2XI = subs.first { it.chapterId == "xi_bab2" }
        val bab1XII = subs.first { it.chapterId == "xii_bab1" }

        val guest = StudentSession(role = StudentAccessMode.TAMU)
        assertTrue(AccessPolicy.canAccessSubChapter(bab1X, subs, false, guest))
        assertTrue(AccessPolicy.canAccessSubChapter(bab1XI, subs, false, guest))
        assertTrue(AccessPolicy.canAccessSubChapter(bab1XII, subs, false, guest))
        assertTrue(AccessPolicy.canAccessLatihan(bab1XI, subs, false, guest))
        assertFalse(AccessPolicy.canAccessSubChapter(bab2X, subs, false, guest))
        assertFalse(AccessPolicy.canAccessLatihan(bab2XI, subs, false, guest))
        assertFalse(AccessPolicy.canAccessQuiz(false, guest))
        assertFalse(AccessPolicy.canAccessUlangan(ClassLevel.X, false, guest))

        val activeXI = StudentSession(
            role = StudentAccessMode.SISWA_AKTIF,
            nis = "10291",
            nisHash = "abc",
            fullName = "Ahmad Azizi",
            gender = "L",
            classLevel = ClassLevel.XI,
            classRoom = "XI IPA 1"
        )
        assertEquals("L", activeXI.gender)
        assertFalse(AccessPolicy.canAccessClassLevel(ClassLevel.X, false, activeXI))
        assertTrue(AccessPolicy.canAccessClassLevel(ClassLevel.XI, false, activeXI))
        assertFalse(AccessPolicy.canAccessClassLevel(ClassLevel.XII, false, activeXI))
        assertTrue(AccessPolicy.canAccessSubChapter(bab1XI, subs, false, activeXI))
        assertTrue(AccessPolicy.canAccessSubChapter(bab2XI, subs, false, activeXI))
        assertFalse(AccessPolicy.canAccessSubChapter(bab1X, subs, false, activeXI))
        assertFalse(AccessPolicy.canAccessSubChapter(bab1XII, subs, false, activeXI))
        assertTrue(AccessPolicy.canAccessQuiz(false, activeXI))
        assertTrue(AccessPolicy.canAccessUlangan(ClassLevel.XI, false, activeXI))
        assertFalse(AccessPolicy.canAccessUlangan(ClassLevel.X, false, activeXI))
        assertFalse(AccessPolicy.canAccessUlangan(null, false, activeXI))

        assertTrue(AccessPolicy.canAccessClassLevel(ClassLevel.X, true, activeXI))
        assertTrue(AccessPolicy.canAccessSubChapter(bab2X, subs, true, guest))
        assertTrue(AccessPolicy.canAccessQuiz(true, guest))
        assertTrue(AccessPolicy.canAccessUlangan(null, true, guest))
    }

    @Test
    fun appThemePreference_parsesKnownAndFallbackValues() {
        assertEquals(AppThemePreference.LIGHT, AppThemePreference.fromName("LIGHT"))
        assertEquals(AppThemePreference.DARK, AppThemePreference.fromName("dark"))
        assertEquals(AppThemePreference.SYSTEM, AppThemePreference.fromName("unknown"))
    }

    @Test
    fun localSyncClient_normalizesServerUrlsWithDefaultSchemeAndPort() {
        assertEquals("", LocalSyncClient.normalizeServerUrl("   "))
        assertEquals("http://192.168.43.1:8765", LocalSyncClient.normalizeServerUrl("192.168.43.1"))
        assertEquals("http://192.168.43.1:9000", LocalSyncClient.normalizeServerUrl("http://192.168.43.1:9000/"))
        assertEquals("https://fisika.sekolah.local:8765", LocalSyncClient.normalizeServerUrl("https://fisika.sekolah.local"))
    }

    @Test
    fun syncBundleCodec_roundTripsConfigMaterialsQuestionsAndStudents() {
        val original = SyncBundle(
            revision = 7L,
            generatedAtMillis = 1733350000000L,
            serverName = "Server Lokal Lab Fisika",
            config = SyncedConfigEntity(
                ulanganQuestionCount = 20L,
                quizCardCount = 30L,
                examDurationMinutes = 45L,
                passingScore = 80L,
                shuffleQuestions = true,
                shuffleOptions = true,
                chapterOverridesJson = encodeStringMap(mapOf("x_bab1" to "Bab 1: Pengukuran Modern")),
                revision = 7L
            ),
            materials = listOf(
                SyncedMaterialEntity(
                    id = "mat_1",
                    classLevel = "XI",
                    chapterTitle = "Bab 1: Dinamika Rotasi",
                    subChapterTitle = "Momen Inersia",
                    summary = "Ringkasan momen inersia benda tegar",
                    contentBody = "Rumus dasar \$I = \\sum m_i r_i^2\$",
                    formula = "I = \\frac{1}{2} m R^2",
                    imageUri = "",
                    videoUri = "https://youtu.be/test",
                    simulationUrl = "sim://rotasi",
                    estimatedMinutes = 12L
                )
            ),
            questions = listOf(
                SyncedQuestionEntity(
                    id = "q_1",
                    classLevel = "XI",
                    chapterId = "xi_bab1",
                    subChapterId = "xi_bab1_1",
                    questionType = "KOMPLEKS",
                    difficultyLevel = "SEDANG",
                    points = 20L,
                    prompt = "Pilih pernyataan benar tentang \$\\tau = I \\alpha\$:",
                    imageUri = "",
                    optionsJson = encodeStringList(listOf("Torsi sebanding α", "Satuan N.m", "Massa tidak berpengaruh", "Arah selalu nol", "Tidak berlaku untuk silinder")),
                    correctIndicesJson = encodeLongList(listOf(0L, 1L)),
                    hint = "Ingat hukum II Newton rotasi",
                    explanation = "Torsi berbanding lurus dengan percepatan sudut."
                )
            ),
            students = listOf(
                SyncedStudentEntity(
                    nisHash = "hash_10291",
                    docId = "doc_1",
                    nis = "10291",
                    fullName = "Ahmad Azizi",
                    gender = "L",
                    classLevel = "XI",
                    classRoom = "XI IPA 1"
                )
            )
        )

        val json = SyncBundleCodec.encode(original)
        val decoded = SyncBundleCodec.decode(json)

        assertEquals(7L, decoded.revision)
        assertEquals("Server Lokal Lab Fisika", decoded.serverName)
        assertEquals(20L, decoded.config.ulanganQuestionCount)
        assertTrue(decoded.config.shuffleOptions)
        assertEquals(1, decoded.materials.size)
        assertEquals("I = \\frac{1}{2} m R^2", decoded.materials[0].formula)
        assertEquals(1, decoded.questions.size)
        assertEquals(listOf(0L, 1L), decoded.questions[0].toPhysicsQuestionDoc().correctIndices)
        assertEquals(1, decoded.students.size)
        assertEquals("10291", decoded.students[0].nis)
        assertEquals(
            "Bab 1: Pengukuran Modern",
            decodeStringMap(decoded.config.chapterOverridesJson)["x_bab1"]
        )
    }

    @Test
    fun curriculumCatalog_formatsExtractsAndMergesChapterOverrides() {
        assertEquals("Bab 1: Pengukuran Dasar", CurriculumCatalog.formatChapterTitle(1, "Pengukuran Dasar"))
        assertEquals("Bab 2: Gerak Melingkar", CurriculumCatalog.formatChapterTitle(2, "Bab 2: Gerak Melingkar"))
        assertEquals(3 to "Dinamika Partikel", CurriculumCatalog.extractChapterNumberAndTitle("Bab 3: Dinamika Partikel", 1))
        assertEquals("Bab 1: Termodinamika", CurriculumCatalog.normalizeImportedChapterTitle("Termodinamika", 1))
        assertEquals("Bab 4: Momentum & Impuls", CurriculumCatalog.normalizeImportedChapterTitle("Bab 4: Momentum & Impuls", 1))

        val merged = CurriculumCatalog.mergeSubChapters(
            adminMaterials = emptyList(),
            chapterTitleOverrides = mapOf("x_bab1" to "Bab 1: Pengukuran & Satuan SI")
        )
        assertEquals("Bab 1: Pengukuran & Satuan SI", merged.first { it.chapterId == "x_bab1" }.chapterTitle)
        assertEquals("Bab 2: Gerak Lurus (Kinematika)", merged.first { it.chapterId == "x_bab2" }.chapterTitle)
    }

    @Test
    fun googleDriveMediaManager_normalizesShareLinksAndExtractsLocalMediaNames() {
        val shareView = "https://drive.google.com/file/d/1AbCDef_234xyz/view?usp=sharing"
        val openLink = "https://drive.google.com/open?id=1AbCDef_234xyz"
        assertEquals("1AbCDef_234xyz", com.example.sync.GoogleDriveMediaManager.extractGoogleDriveFileId(shareView))
        assertEquals("1AbCDef_234xyz", com.example.sync.GoogleDriveMediaManager.extractGoogleDriveFileId(openLink))
        assertEquals(
            "https://drive.google.com/uc?export=view&id=1AbCDef_234xyz",
            com.example.sync.GoogleDriveMediaManager.normalizeShareableMediaUrl(shareView)
        )
        assertEquals(
            "https://drive.google.com/file/d/1AbCDef_234xyz/preview",
            com.example.sync.GoogleDriveMediaManager.normalizeVideoShareUrl(shareView)
        )
        val candidates = com.example.sync.GoogleDriveMediaManager.buildImageCandidateUrls(shareView)
        assertTrue(candidates.contains("https://drive.google.com/uc?export=view&id=1AbCDef_234xyz"))
        assertTrue(candidates.contains("https://lh3.googleusercontent.com/d/1AbCDef_234xyz"))

        assertEquals(
            "diagram_newton_01.jpg",
            com.example.sync.GoogleDriveMediaManager.extractLocalMediaFileName("file:///data/user/0/com.app/files/media_uploads/diagram_newton_01.jpg")
        )
        assertEquals(null, com.example.sync.GoogleDriveMediaManager.extractLocalMediaFileName("file:///data/media_uploads/../secret.txt"))
        assertEquals("img_01.png", com.example.sync.LocalSyncServer.sanitizeMediaFileName("img_01.png"))
        assertEquals(null, com.example.sync.LocalSyncServer.sanitizeMediaFileName("../secret.png"))
        assertEquals("image/png", com.example.sync.LocalSyncServer.guessMediaContentType("diagram.PNG"))
    }

    @Test
    fun questionBank_mergesSystemAndAdminQuestionsWithOverrideHideAndStrictSubChapter() {
        val adminCustom = PhysicsQuestionDoc(
            id = "admin_q_1",
            classLevel = "X",
            chapterId = "x_bab1",
            subChapterId = "custom_sub_99",
            questionType = "PILIHAN_GANDA",
            difficultyLevel = "MUDAH",
            points = 10L,
            prompt = "Soal admin baru",
            options = listOf("A", "B", "C", "D"),
            correctIndices = listOf(0L)
        )
        val systemOverride = PhysicsQuestionDoc(
            id = "px_1",
            classLevel = "X",
            chapterId = "x_bab1",
            subChapterId = "x_1_1",
            questionType = "PILIHAN_GANDA",
            difficultyLevel = "SEDANG",
            points = 20L,
            prompt = "Soal px_1 yang diedit admin",
            options = listOf("1", "2", "3", "4"),
            correctIndices = listOf(1L)
        )
        val overrides = mapOf(
            QuizExamConfig.OVERRIDE_HIDDEN_SYS_Q_KEY to "px_2",
            QuizExamConfig.OVERRIDE_LATIHAN_COUNT_KEY to "15"
        )
        val cfg = QuizExamConfig(chapterTitleOverrides = overrides)
        assertEquals(15, cfg.resolvedLatihanQuestionCount())
        assertEquals(10, QuizExamConfig().resolvedLatihanQuestionCount())

        val mergedDocs = QuestionBank.mergedQuestionDocs(
            adminDocs = listOf(adminCustom, systemOverride),
            overrides = overrides
        )
        assertTrue(mergedDocs.any { it.id == "admin_q_1" })
        assertTrue(mergedDocs.any { it.id == "px_1" && it.prompt == "Soal px_1 yang diedit admin" })
        assertEquals(1, mergedDocs.count { it.id == "px_1" })
        assertFalse(mergedDocs.any { it.id == "px_2" })

        val customSubQuestions = QuestionBank.questionsForSubChapter(
            subChapterId = "custom_sub_99",
            extra = listOf(adminCustom.toPhysicsQuestion(), systemOverride.toPhysicsQuestion()),
            hiddenSystemIds = cfg.hiddenSystemQuestionIds()
        )
        assertEquals(1, customSubQuestions.size)
        assertEquals("admin_q_1", customSubQuestions[0].id)

        val emptySubQuestions = QuestionBank.questionsForSubChapter(
            subChapterId = "sub_tanpa_soal",
            extra = listOf(adminCustom.toPhysicsQuestion()),
            hiddenSystemIds = cfg.hiddenSystemQuestionIds()
        )
        assertTrue(emptySubQuestions.isEmpty())
    }

    @Test
    fun ulanganPolicy_isolatesClassesAndEnforcesScheduleTargetAndNisQuota() {
        val policyX = ClassUlanganPolicy(
            classLevel = ClassLevel.X,
            availabilityMode = UlanganAvailabilityMode.SCHEDULED,
            scheduleStartMillis = 1_000_000L,
            scheduleEndMillis = 2_000_000L,
            maxAttempts = 2,
            targetMode = UlanganTargetMode.SPECIFIC_CLASSROOMS,
            targetClassRooms = listOf("X IPA 1", "X IPA 2")
        )
        val policyXI = ClassUlanganPolicy(
            classLevel = ClassLevel.XI,
            availabilityMode = UlanganAvailabilityMode.CLOSED,
            maxAttempts = 1,
            targetMode = UlanganTargetMode.REMEDIAL_NIS,
            remedialNisList = listOf("10291")
        )
        val policyXII = ClassUlanganPolicy(classLevel = ClassLevel.XII)

        val overrides = QuizExamConfig.withUpdatedUlanganPolicies(
            overrides = emptyMap(),
            policies = mapOf(ClassLevel.X to policyX, ClassLevel.XI to policyXI, ClassLevel.XII to policyXII)
        )
        val cfg = QuizExamConfig(chapterTitleOverrides = overrides)
        assertEquals(policyX.normalized(), cfg.policyForClass(ClassLevel.X))
        assertEquals(policyXI.normalized(), cfg.policyForClass(ClassLevel.XI))
        assertEquals(policyXII.normalized(), cfg.policyForClass(ClassLevel.XII))

        val codecRoundTrip = ClassUlanganPolicyCodec.decode(ClassLevel.X, ClassUlanganPolicyCodec.encode(policyX))
        assertEquals(policyX.normalized(), codecRoundTrip)

        val siswaX1 = StudentSession(
            role = StudentAccessMode.SISWA_AKTIF,
            nis = "10001",
            nisHash = "h1",
            fullName = "Budi",
            classLevel = ClassLevel.X,
            classRoom = "X IPA 1"
        )
        val siswaX3 = siswaX1.copy(nis = "10003", classRoom = "X IPA 3")

        // Before schedule start -> blocked
        assertFalse(AccessPolicy.evaluateUlanganAccess(ClassLevel.X, false, siswaX1, policyX, attemptsUsed = 0, nowMillis = 500_000L).isAllowed)
        // Inside schedule & allowed classroom & 1/2 attempts -> allowed
        assertTrue(AccessPolicy.evaluateUlanganAccess(ClassLevel.X, false, siswaX1, policyX, attemptsUsed = 1, nowMillis = 1_500_000L).isAllowed)
        // Exhausted 2/2 attempts -> blocked
        assertFalse(AccessPolicy.evaluateUlanganAccess(ClassLevel.X, false, siswaX1, policyX, attemptsUsed = 2, nowMillis = 1_500_000L).isAllowed)
        // After schedule end -> blocked
        assertFalse(AccessPolicy.evaluateUlanganAccess(ClassLevel.X, false, siswaX1, policyX, attemptsUsed = 0, nowMillis = 2_500_000L).isAllowed)
        // Wrong classroom -> blocked
        assertFalse(AccessPolicy.evaluateUlanganAccess(ClassLevel.X, false, siswaX3, policyX, attemptsUsed = 0, nowMillis = 1_500_000L).isAllowed)

        // Remedial NIS check (when OPEN)
        val remedialPolicy = policyXI.copy(availabilityMode = UlanganAvailabilityMode.OPEN)
        val siswaXIAllowed = siswaX1.copy(nis = "10291", classLevel = ClassLevel.XI, classRoom = "XI IPA 1")
        val siswaXIDenied = siswaX1.copy(nis = "99999", classLevel = ClassLevel.XI, classRoom = "XI IPA 1")
        assertTrue(AccessPolicy.evaluateUlanganAccess(ClassLevel.XI, false, siswaXIAllowed, remedialPolicy, attemptsUsed = 0).isAllowed)
        assertFalse(AccessPolicy.evaluateUlanganAccess(ClassLevel.XI, false, siswaXIDenied, remedialPolicy, attemptsUsed = 0).isAllowed)

        // Admin bypasses even CLOSED
        assertTrue(AccessPolicy.evaluateUlanganAccess(ClassLevel.XI, true, siswaXIDenied, policyXI, attemptsUsed = 5).isAllowed)
    }

    @Test
    fun chapterPackages_buildsBuiltInAndCustomChaptersAndFiltersQuestions() {
        val customMat = PhysicsMaterialDoc(
            id = "mat_x_4",
            classLevel = "X",
            chapterTitle = "Bab 4: Momentum & Impuls",
            subChapterTitle = "4.1 Impuls dan Tumbukan",
            summary = "Ringkasan"
        )
        val customQ = PhysicsQuestionDoc(
            id = "q_x_4_1",
            classLevel = "X",
            chapterId = customMat.toSubChapter().chapterId,
            subChapterId = "mat_x_4",
            questionType = "PILIHAN_GANDA",
            difficultyLevel = "MUDAH",
            points = 10L,
            prompt = "Soal Momentum",
            options = listOf("A", "B", "C", "D"),
            correctIndices = listOf(0L)
        )
        val packages = CurriculumCatalog.chapterPackagesForClass(
            level = ClassLevel.X,
            adminMaterials = listOf(customMat)
        )
        assertEquals(4, packages.size)
        val bab1Pkg = packages.first { it.chapterOrderKey == "x_bab1" }
        val bab4Pkg = packages.first { it.chapterTitle == "Bab 4: Momentum & Impuls" }

        val bab1Qs = QuestionBank.questionsForChapterUlangan(
            chapterPackage = bab1Pkg,
            limit = 50,
            extra = listOf(customQ.toPhysicsQuestion()),
            shuffleQuestions = false
        )
        assertTrue(bab1Qs.isNotEmpty())
        assertTrue(bab1Qs.all { it.chapterId == "x_bab1" || it.subChapterId in bab1Pkg.subChapterIds })

        val bab4Qs = QuestionBank.questionsForChapterUlangan(
            chapterPackage = bab4Pkg,
            limit = 50,
            extra = listOf(customQ.toPhysicsQuestion()),
            shuffleQuestions = false
        )
        assertEquals(1, bab4Qs.size)
        assertEquals("q_x_4_1", bab4Qs[0].id)
    }

    @Test
    fun curriculumCatalog_mergesEditsAndDeletionsOfSystemAndAdminMaterials() {
        val editedSystemCalipers = PhysicsMaterialDoc(
            id = "x_1_2",
            classLevel = "X",
            chapterTitle = "Bab 1: Pengukuran & Besaran",
            subChapterTitle = "1.2 Alat Ukur Presisi (Revisi Admin)",
            summary = "Ringkasan revisi alat ukur",
            contentBody = "Penjelasan terbaru jangka sorong dan mikrometer.",
            formula = "Hasil = SU + (SN × NST)",
            estimatedMinutes = 10L
        )
        val pureAdminMat = PhysicsMaterialDoc(
            id = "mat_custom_x_1",
            classLevel = "X",
            chapterTitle = "Bab 1: Pengukuran & Besaran",
            subChapterTitle = "1.3 Ketidakpastian Pengukuran",
            summary = "Ketidakpastian tunggal dan berulang"
        )
        val overrides = mapOf(
            QuizExamConfig.OVERRIDE_HIDDEN_SYS_M_KEY to "x_2_1"
        )
        val cfg = QuizExamConfig(chapterTitleOverrides = overrides)
        assertEquals(setOf("x_2_1"), cfg.hiddenSystemMaterialIds())

        val mergedSubs = CurriculumCatalog.mergeSubChapters(
            adminMaterials = listOf(editedSystemCalipers, pureAdminMat),
            chapterTitleOverrides = overrides
        )
        assertEquals(1, mergedSubs.count { it.id == "x_1_2" })
        val editedSub = mergedSubs.first { it.id == "x_1_2" }
        assertEquals("1.2 Alat Ukur Presisi (Revisi Admin)", editedSub.title)
        assertEquals("x_bab1", editedSub.chapterId)
        assertFalse(editedSub.isCustomAdmin)
        assertEquals(com.example.data.InteractiveWidgetType.VERNIER_CALIPER_SIM, editedSub.widgetType)
        assertFalse(mergedSubs.any { it.id == "x_2_1" })
        assertTrue(mergedSubs.any { it.id == "mat_custom_x_1" && it.isCustomAdmin })

        val mergedDocs = CurriculumCatalog.mergedMaterialDocs(
            adminDocs = listOf(editedSystemCalipers, pureAdminMat),
            overrides = overrides
        )
        assertEquals(1, mergedDocs.count { it.id == "x_1_2" })
        assertEquals("1.2 Alat Ukur Presisi (Revisi Admin)", mergedDocs.first { it.id == "x_1_2" }.subChapterTitle)
        assertFalse(mergedDocs.any { it.id == "x_2_1" })
        assertTrue(mergedDocs.any { it.id == "mat_custom_x_1" })
        assertTrue(mergedDocs.any { it.id == "x_1_1" })
    }

    @Test
    fun quizCardFilter_filtersByClassChapterAndSubChapterAndHandlesEmptyPool() {
        val packagesX = CurriculumCatalog.chapterPackagesForClass(
            level = ClassLevel.X,
            adminMaterials = emptyList()
        )
        val bab1Pkg = packagesX.first { it.chapterOrderKey == "x_bab1" }
        val bab1Questions = QuestionBank.questionsMatchingFilter(
            classLevel = ClassLevel.X,
            chapterPackage = bab1Pkg,
            subChapterId = null
        )
        assertTrue(bab1Questions.isNotEmpty())
        assertTrue(bab1Questions.all { it.classLevel == ClassLevel.X && (it.chapterId == "x_bab1" || it.subChapterId in bab1Pkg.subChapterIds) })

        val sub1Id = bab1Pkg.subChapterIds.first()
        val sub1Deck = QuestionBank.quizDeck30(
            classLevel = ClassLevel.X,
            chapterPackage = bab1Pkg,
            subChapterId = sub1Id,
            cardCount = 30,
            shuffleQuestions = false
        )
        assertTrue(sub1Deck.isNotEmpty())
        assertTrue(sub1Deck.all { it.subChapterId == sub1Id })

        val emptyDeck = QuestionBank.quizDeck30(
            classLevel = ClassLevel.X,
            chapterPackage = bab1Pkg,
            subChapterId = "non_existent_subchapter",
            cardCount = 30
        )
        assertTrue(emptyDeck.isEmpty())
    }

    @Test
    fun studentProfile_preservesEditableEmailAndPhotoWhileKeepingIdentityFields() {
        val session = StudentSession(
            role = StudentAccessMode.SISWA_AKTIF,
            nis = "123456",
            nisHash = "hash_123456",
            fullName = "Rani Putri",
            gender = "P",
            classLevel = ClassLevel.XI,
            classRoom = "XI IPA 2",
            email = "rani.putri@sekolah.sch.id",
            photoUri = "https://drive.google.com/uc?export=view&id=samplePhoto123"
        )
        assertEquals("123456", session.nis)
        assertEquals("Rani Putri", session.fullName)
        assertEquals("XI IPA 2", session.classRoom)
        assertEquals("P", session.gender)
        assertEquals("rani.putri@sekolah.sch.id", session.email)
        assertEquals("https://drive.google.com/uc?export=view&id=samplePhoto123", session.photoUri)
    }

    @Test
    fun clientSyncSettings_roundTripsAndCoexistsWithOtherConfigOverrides() {
        val defaultSettings = QuizExamConfig().clientSyncSettings()
        assertTrue(defaultSettings.enableOnlineSync)
        assertTrue(defaultSettings.enableOfflineLocalSync)
        assertEquals("", defaultSettings.defaultLocalServerUrl)

        val custom = ClientSyncSettings(
            enableOnlineSync = false,
            enableOfflineLocalSync = true,
            defaultLocalServerUrl = "  192.168.43.1:8765  "
        )
        val encoded = ClientSyncSettingsCodec.encode(custom)
        val decoded = ClientSyncSettingsCodec.decode(encoded)
        assertFalse(decoded.enableOnlineSync)
        assertTrue(decoded.enableOfflineLocalSync)
        assertEquals("192.168.43.1:8765", decoded.defaultLocalServerUrl)

        val initialOverrides = mapOf(
            QuizExamConfig.OVERRIDE_LATIHAN_COUNT_KEY to "12",
            "x_bab1" to "Bab 1: Besaran & Satuan"
        )
        val mergedOverrides = QuizExamConfig.withUpdatedClientSyncSettings(initialOverrides, custom)
        val cfg = QuizExamConfig(chapterTitleOverrides = mergedOverrides)
        assertEquals(12, cfg.resolvedLatihanQuestionCount())
        assertEquals("Bab 1: Besaran & Satuan", cfg.chapterTitleOverrides["x_bab1"])
        assertEquals(custom.normalized(), cfg.clientSyncSettings())

        // Resetting back to defaults removes the override key cleanly
        val resetOverrides = QuizExamConfig.withUpdatedClientSyncSettings(mergedOverrides, ClientSyncSettings())
        assertFalse(resetOverrides.containsKey(QuizExamConfig.OVERRIDE_SYNC_SETTINGS_KEY))
        assertEquals(ClientSyncSettings(), QuizExamConfig(chapterTitleOverrides = resetOverrides).clientSyncSettings())
    }

    @Test
    fun examExitPassword_defaultsTo123456_updatesAndResets() {
        val defaultCfg = QuizExamConfig()
        assertFalse(defaultCfg.hasCustomExamExitPassword())
        assertTrue(defaultCfg.verifyExamExitPassword("123456"))
        assertFalse(defaultCfg.verifyExamExitPassword("654321"))
        assertFalse(defaultCfg.verifyExamExitPassword(""))

        val customOverrides = QuizExamConfig.withUpdatedExamExitPassword(
            overrides = mapOf(QuizExamConfig.OVERRIDE_LATIHAN_COUNT_KEY to "12"),
            newPassword = "  ujian2026  "
        )
        val customCfg = QuizExamConfig(chapterTitleOverrides = customOverrides)
        assertTrue(customCfg.hasCustomExamExitPassword())
        assertEquals(12, customCfg.resolvedLatihanQuestionCount())
        assertFalse(customCfg.verifyExamExitPassword("123456"))
        assertTrue(customCfg.verifyExamExitPassword("ujian2026"))

        // Resetting to null or default restores "123456"
        val resetOverrides = QuizExamConfig.withUpdatedExamExitPassword(customOverrides, null)
        val resetCfg = QuizExamConfig(chapterTitleOverrides = resetOverrides)
        assertFalse(resetCfg.hasCustomExamExitPassword())
        assertTrue(resetCfg.verifyExamExitPassword("123456"))
        assertFalse(resetCfg.verifyExamExitPassword("ujian2026"))
    }

    @Test
    fun assessmentSessionState_antiCheatLockAppliesOnlyDuringActiveUlangan() {
        val sampleQ = QuestionBank.allQuestions.first()
        val activeUlangan = com.example.ui.AssessmentSessionState(
            mode = com.example.data.AssessmentMode.ULANGAN,
            subjectId = "fisika",
            moduleId = "utama_X",
            title = "Ulangan Utama",
            questions = listOf(sampleQ)
        )
        assertTrue(activeUlangan.isAntiCheatLocked)
        assertFalse(activeUlangan.copy(isSubmitted = true).isAntiCheatLocked)

        val activeLatihan = activeUlangan.copy(mode = com.example.data.AssessmentMode.LATIHAN)
        assertFalse(activeLatihan.isAntiCheatLocked)
    }

    @Test
    fun quizExamConfig_showUlanganReviewDefaultsFalseAndRespectsOverride() {
        val defaultCfg = QuizExamConfig()
        assertFalse(defaultCfg.showUlanganReviewAfterSubmit())

        val enabledCfg = QuizExamConfig(
            chapterTitleOverrides = mapOf(QuizExamConfig.OVERRIDE_SHOW_ULANGAN_REVIEW_KEY to "true")
        )
        assertTrue(enabledCfg.showUlanganReviewAfterSubmit())

        val disabledCfg = QuizExamConfig(
            chapterTitleOverrides = mapOf(QuizExamConfig.OVERRIDE_SHOW_ULANGAN_REVIEW_KEY to "false")
        )
        assertFalse(disabledCfg.showUlanganReviewAfterSubmit())
    }

    @Test
    fun studentNis_strictlyEnforcesUpTo6DigitsOnly() {
        assertEquals(6, AccessPolicy.MAX_STUDENT_NIS_DIGITS)
        assertEquals("202601", AccessPolicy.sanitizeNisInput(" 20260199 "))
        assertEquals("1234", AccessPolicy.sanitizeNisInput("12a34b"))
        assertEquals("", AccessPolicy.sanitizeNisInput("abcdef"))

        assertTrue(AccessPolicy.isValidStudentNis("1"))
        assertTrue(AccessPolicy.isValidStudentNis("202601"))
        assertFalse(AccessPolicy.isValidStudentNis(""))
        assertFalse(AccessPolicy.isValidStudentNis("1234567"))
        assertFalse(AccessPolicy.isValidStudentNis("12A45"))

        val parsed = ImportParsers.parseStudentsText(
            """
            202601|Andi Pratama|L|X|X IPA 1|andi@sekolah.id
            1234567|Budi Panjang|L|X|X IPA 1|budi@sekolah.id
            12AB34|Citra Huruf|P|XI|XI IPA 2|citra@sekolah.id
            """.trimIndent()
        )
        assertEquals(1, parsed.items.size)
        assertEquals("202601", parsed.items.first().nis)
        assertTrue(parsed.warnings.size >= 2)
    }

    @Test
    fun adminDriveConfigAndCollisionFreeNaming_matchSpecification() {
        assertEquals("studio08digital@gmail.com", GoogleDriveMediaManager.ADMIN_DEFAULT_EMAIL)
        assertEquals("cerdasfisika app", GoogleDriveMediaManager.ROOT_FOLDER_NAME)
        assertEquals("materi", DriveMediaFolder.MATERI.subfolderName)
        assertEquals("soal", DriveMediaFolder.SOAL.subfolderName)

        val nameA = GoogleDriveMediaManager.buildCollisionFreeFileName("materi", "X", "png", 1700000000000L, "abcd1234")
        val nameB = GoogleDriveMediaManager.buildCollisionFreeFileName("materi", "X", "png", 1700000000000L, "efgh5678")
        assertEquals("cf_materi_X_1700000000000_abcd1234.png", nameA)
        assertFalse(nameA == nameB)

        val url1 = "https://drive.google.com/file/d/1AbCdEfGhIjK/view?usp=sharing"
        val url2 = "https://lh3.googleusercontent.com/d/1AbCdEfGhIjK"
        val url3 = "https://drive.google.com/uc?export=view&id=9ZyXwVuTsRq"
        assertEquals("gd_1AbCdEfGhIjK", ClassScopedMediaCache.cacheKeyForUri(url1))
        assertEquals(ClassScopedMediaCache.cacheKeyForUri(url1), ClassScopedMediaCache.cacheKeyForUri(url2))
        assertEquals("gd_9ZyXwVuTsRq", ClassScopedMediaCache.cacheKeyForUri(url3))

        val httpA = "https://example.com/gambar.png?v=1"
        val httpB = "https://example.com/gambar.png?v=2"
        val keyA = ClassScopedMediaCache.cacheKeyForUri(httpA)
        val keyB = ClassScopedMediaCache.cacheKeyForUri(httpB)
        assertTrue(keyA.startsWith("url_"))
        assertTrue(keyB.startsWith("url_"))
        assertFalse(keyA == keyB)

        assertTrue(
            GoogleDriveMediaManager.isQuotaExceededError(
                403,
                """{"error":{"errors":[{"reason":"storageQuotaExceeded"}]}}"""
            )
        )
        assertFalse(
            GoogleDriveMediaManager.isQuotaExceededError(
                403,
                """{"error":{"errors":[{"reason":"userRateLimitExceeded"}]}}"""
            )
        )
    }

    @Test
    fun classScopedMediaCache_filtersRemoteAndLocalMediaStrictlyByClassLevel() {
        val materials = listOf(
            SyncedMaterialEntity(
                id = "m_x",
                classLevel = "X",
                chapterTitle = "Bab 1",
                subChapterTitle = "Besaran",
                summary = "Ringkasan",
                contentBody = "Isi",
                formula = "",
                imageUri = "https://drive.google.com/uc?export=view&id=DRIVE_MAT_X",
                videoUri = "",
                simulationUrl = "",
                estimatedMinutes = 10L,
                createdAtMillis = 1L
            ),
            SyncedMaterialEntity(
                id = "m_xi",
                classLevel = "XI",
                chapterTitle = "Bab 1",
                subChapterTitle = "Dinamika",
                summary = "Ringkasan",
                contentBody = "Isi",
                formula = "",
                imageUri = "https://drive.google.com/uc?export=view&id=DRIVE_MAT_XI",
                videoUri = "",
                simulationUrl = "",
                estimatedMinutes = 10L,
                createdAtMillis = 1L
            ),
            SyncedMaterialEntity(
                id = "m_xii_local",
                classLevel = "XII",
                chapterTitle = "Bab 1",
                subChapterTitle = "Listrik",
                summary = "Ringkasan",
                contentBody = "Isi",
                formula = "",
                imageUri = "file:///data/user/0/com.digistudio.cerdasfisika/files/media_uploads/cf_materi_XII_1_a.jpg",
                videoUri = "",
                simulationUrl = "",
                estimatedMinutes = 10L,
                createdAtMillis = 1L
            )
        )

        val questions = listOf(
            SyncedQuestionEntity(
                id = "q_x",
                classLevel = "X",
                chapterId = "c1",
                subChapterId = "s1",
                questionType = QuestionType.PILIHAN_GANDA.name,
                difficultyLevel = DifficultyLevel.SEDANG.name,
                points = 10L,
                prompt = "Soal X",
                imageUri = "https://drive.google.com/uc?export=view&id=DRIVE_SOAL_X",
                optionsJson = encodeStringList(
                    listOf(
                        QuestionOptionCodec.encode("Opsi A", "https://drive.google.com/uc?export=view&id=DRIVE_OPT_X_A"),
                        "Opsi B"
                    )
                ),
                correctIndicesJson = encodeLongList(listOf(0L)),
                hint = "",
                explanation = "",
                createdAtMillis = 1L
            ),
            SyncedQuestionEntity(
                id = "q_xii",
                classLevel = "XII",
                chapterId = "c2",
                subChapterId = "s2",
                questionType = QuestionType.PILIHAN_GANDA.name,
                difficultyLevel = DifficultyLevel.SEDANG.name,
                points = 10L,
                prompt = "Soal XII",
                imageUri = "https://drive.google.com/uc?export=view&id=DRIVE_SOAL_XII",
                optionsJson = encodeStringList(
                    listOf(
                        QuestionOptionCodec.encode("Opsi A", "file:///data/user/0/com.digistudio.cerdasfisika/files/media_uploads/cf_soal_XII_opt.png"),
                        "Opsi B"
                    )
                ),
                correctIndicesJson = encodeLongList(listOf(0L)),
                hint = "",
                explanation = "",
                createdAtMillis = 1L
            )
        )

        val remoteX = ClassScopedMediaCache.collectRemoteMediaUrlsForClass(ClassLevel.X, materials, questions)
        assertEquals(
            setOf(
                "https://drive.google.com/uc?export=view&id=DRIVE_MAT_X",
                "https://drive.google.com/uc?export=view&id=DRIVE_SOAL_X",
                "https://drive.google.com/uc?export=view&id=DRIVE_OPT_X_A"
            ),
            remoteX
        )

        val remoteXI = ClassScopedMediaCache.collectRemoteMediaUrlsForClass(ClassLevel.XI, materials, questions)
        assertEquals(setOf("https://drive.google.com/uc?export=view&id=DRIVE_MAT_XI"), remoteXI)

        val localXII = ClassScopedMediaCache.collectLocalMediaNamesForClass(ClassLevel.XII, materials, questions)
        assertEquals(setOf("cf_materi_XII_1_a.jpg", "cf_soal_XII_opt.png"), localXII)

        val settings = ClientSyncSettings(
            enableOnlineSync = true,
            enableOfflineLocalSync = true,
            defaultLocalServerUrl = "192.168.1.5:8765",
            driveBundleUrl = "https://drive.google.com/uc?export=download&id=BUNDLE_ID_123"
        )
        val decodedSettings = ClientSyncSettingsCodec.decode(ClientSyncSettingsCodec.encode(settings))
        assertEquals(settings.driveBundleUrl, decodedSettings.driveBundleUrl)
        assertEquals("192.168.1.5:8765", decodedSettings.defaultLocalServerUrl)
    }

    @Test
    fun studentProfilePhotoNaming_usesFotoProfilFolderAndSanitizesNisAndName() {
        assertEquals("foto profil", DriveMediaFolder.FOTO_PROFIL.subfolderName)
        assertEquals(
            "202601_Andi Pratama.jpg",
            GoogleDriveMediaManager.buildStudentProfilePhotoFileName(
                nis = " 202601 ",
                fullName = "Andi Pratama"
            )
        )
        assertEquals(
            "tamu_Siswa Tamu.jpg",
            GoogleDriveMediaManager.buildStudentProfilePhotoFileName(
                nis = "   ",
                fullName = "Siswa Tamu"
            )
        )
        assertEquals(
            "202602_Siti Aminah.jpg",
            GoogleDriveMediaManager.buildStudentProfilePhotoFileName(
                nis = "2026/02",
                fullName = "Siti:Aminah*?"
            )
        )
    }

    @Test
    fun clientReportCodec_preservesProfileMetadataProgressAndAssessments() {
        val original = ClientStudentReportDoc(
            id = "nis_abc123",
            reportId = "nis_abc123",
            clientDeviceId = "dev_phone998877",
            role = StudentAccessMode.SISWA_AKTIF.firestoreValue,
            nis = "202601",
            nisHash = "abc123",
            fullName = "Budi Santoso",
            classLevel = "XI",
            classRoom = "XI IPA 2",
            email = "budi@sekolah.sch.id",
            photoUri = "file:///data/user/0/com.digistudio.cerdasfisika/files/profile_photos/202601_Budi Santoso.jpg",
            photoFileName = "202601_Budi Santoso.jpg",
            photoDriveUrl = "https://drive.google.com/uc?export=view&id=PHOTO_ID_1",
            photoDriveStatus = "UPLOADED",
            pendingPhotoBase64 = "",
            totalXp = 420L,
            completedModulesCount = 3L,
            completedModuleIds = listOf("bab1_sub1", "bab1_sub2", "bab2_sub1"),
            notesCount = 2L,
            assessmentCount = 2L,
            bestQuizScore = 1500L,
            avgExamScore = 88L,
            assessmentSummaries = listOf("Ulangan Dinamika - 90%", "Latihan Usaha - 86%"),
            lastActivityTitle = "Menyelesaikan Ulangan Dinamika",
            updatedAtMillis = 1_765_000_000_000L
        )

        val json = ClientReportCodec.encode(original)
        val decoded = ClientReportCodec.decode(json)

        assertEquals(original.reportId, decoded.reportId)
        assertEquals(original.nis, decoded.nis)
        assertEquals(original.fullName, decoded.fullName)
        assertEquals(original.classLevel, decoded.classLevel)
        assertEquals(original.classRoom, decoded.classRoom)
        assertEquals(original.photoFileName, decoded.photoFileName)
        assertEquals(original.photoDriveUrl, decoded.photoDriveUrl)
        assertEquals(original.photoDriveStatus, decoded.photoDriveStatus)
        assertEquals(original.totalXp, decoded.totalXp)
        assertEquals(original.completedModuleIds, decoded.completedModuleIds)
        assertEquals(original.assessmentSummaries, decoded.assessmentSummaries)
        assertEquals(original.bestQuizScore, decoded.bestQuizScore)
        assertEquals(original.avgExamScore, decoded.avgExamScore)

        val roomEntity = ClientReportCodec.toRoomEntity(decoded, pendingCloudUpload = true)
        assertTrue(roomEntity.pendingCloudUpload)
        assertEquals(original.photoFileName, roomEntity.photoFileName)
    }

    @Test
    fun groupAndSortClientReports_groupsByClassSortsAndFiltersCorrectly() {
        val reports = listOf(
            ClientStudentReportDoc(
                id = "r_guest",
                reportId = "r_guest",
                role = StudentAccessMode.TAMU.firestoreValue,
                fullName = "Zaki Tamu",
                classLevel = "X",
                classRoom = "",
                updatedAtMillis = 100L
            ),
            ClientStudentReportDoc(
                id = "r_xi_b",
                reportId = "r_xi_b",
                role = StudentAccessMode.SISWA_AKTIF.firestoreValue,
                nis = "202611",
                fullName = "Citra Lestari",
                classLevel = "XI",
                classRoom = "XI IPA 2",
                updatedAtMillis = 200L
            ),
            ClientStudentReportDoc(
                id = "r_xi_a",
                reportId = "r_xi_a",
                role = StudentAccessMode.SISWA_AKTIF.firestoreValue,
                nis = "202610",
                fullName = "Ahmad Fauzan",
                classLevel = "XI",
                classRoom = "XI IPA 1",
                updatedAtMillis = 300L
            ),
            ClientStudentReportDoc(
                id = "r_x_1",
                reportId = "r_x_1",
                role = StudentAccessMode.SISWA_AKTIF.firestoreValue,
                nis = "202601",
                fullName = "Dewi Kartika",
                classLevel = "X",
                classRoom = "X-1",
                photoFileName = "202601_Dewi Kartika.jpg",
                updatedAtMillis = 400L
            ),
            ClientStudentReportDoc(
                id = "r_xii_1",
                reportId = "r_xii_1",
                role = StudentAccessMode.SISWA_AKTIF.firestoreValue,
                nis = "202620",
                fullName = "Rina Wijaya",
                classLevel = "XII",
                classRoom = "XII IPA 1",
                updatedAtMillis = 500L
            )
        )

        val allGrouped = groupAndSortClientReports(reports)
        assertEquals(
            listOf(
                ClientReportGroupKey.KELAS_X,
                ClientReportGroupKey.KELAS_XI,
                ClientReportGroupKey.KELAS_XII,
                ClientReportGroupKey.TAMU
            ),
            allGrouped.keys.toList()
        )
        assertEquals(listOf("r_xi_a", "r_xi_b"), allGrouped[ClientReportGroupKey.KELAS_XI]?.map { it.reportId })

        val onlyXi = groupAndSortClientReports(reports, groupFilter = ClientReportGroupKey.KELAS_XI)
        assertEquals(setOf(ClientReportGroupKey.KELAS_XI), onlyXi.keys)
        assertEquals(2, onlyXi[ClientReportGroupKey.KELAS_XI]?.size)

        val searchByPhotoName = groupAndSortClientReports(reports, searchQuery = "202601_Dewi")
        assertEquals(setOf(ClientReportGroupKey.KELAS_X), searchByPhotoName.keys)
        assertEquals(listOf("r_x_1"), searchByPhotoName[ClientReportGroupKey.KELAS_X]?.map { it.reportId })
    }
}

