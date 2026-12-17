package com.example.data

object CurriculumCatalog {
    val chapters: List<PhysicsChapter> = listOf(
        // === KELAS X ===
        PhysicsChapter("x_bab1", ClassLevel.X, 1, "Bab 1: Pengukuran & Besaran", "Besaran pokok, turunan, alat ukur presisi, dan angka penting."),
        PhysicsChapter("x_bab2", ClassLevel.X, 2, "Bab 2: Gerak Lurus (Kinematika)", "Jarak, perpindahan, GLB, GLBB, dan gerak jatuh bebas."),
        PhysicsChapter("x_bab3", ClassLevel.X, 3, "Bab 3: Dinamika & Hukum Newton", "Hukum I, II, III Newton, gaya gesek, dan gaya normal."),

        // === KELAS XI ===
        PhysicsChapter("xi_bab1", ClassLevel.XI, 1, "Bab 1: Usaha, Energi & Daya", "Usaha gaya, energi kinetik, energi potensial, dan kekekalan energi."),
        PhysicsChapter("xi_bab2", ClassLevel.XI, 2, "Bab 2: Fluida Statis & Dinamis", "Tekanan hidrostatis, hukum Pascal, Archimedes, dan Bernoulli."),
        PhysicsChapter("xi_bab3", ClassLevel.XI, 3, "Bab 3: Gelombang & Bunyi", "Gelombang mekanik, cepat rambat, efek Doppler, dan resonansi."),

        // === KELAS XII ===
        PhysicsChapter("xii_bab1", ClassLevel.XII, 1, "Bab 1: Listrik Statis & Dinamis", "Hukum Coulomb, Hukum Ohm, hambatan seri-paralel, dan Kirchhoff."),
        PhysicsChapter("xii_bab2", ClassLevel.XII, 2, "Bab 2: Induksi Elektromagnetik", "Gaya Lorentz, fluks magnetik, Hukum Faraday, dan transformator."),
        PhysicsChapter("xii_bab3", ClassLevel.XII, 3, "Bab 3: Fisika Modern & Inti", "Efek fotolistrik, dualisme gelombang-partikel, dan peluruhan radioaktif.")
    )

    val subChapters: List<PhysicsSubChapter> = listOf(
        // --- KELAS X ---
        PhysicsSubChapter(
            id = "x_1_1",
            classLevel = ClassLevel.X,
            chapterId = "x_bab1",
            chapterTitle = "Bab 1: Pengukuran & Besaran",
            title = "1.1 Besaran Pokok, Turunan & Dimensi",
            summary = "Memahami 7 besaran pokok SI dan cara menurunkan dimensi besaran fisika.",
            contentBody = "Pengukuran dalam fisika menggunakan Sistem Internasional (SI) agar seragam di seluruh dunia. Tujuh besaran pokok meliputi Panjang (m), Massa (kg), Waktu (s), Suhu (K), Kuat Arus (A), Intensitas Cahaya (cd), dan Jumlah Zat (mol). Besaran turunan seperti kecepatan, gaya, dan energi diturunkan dari kombinasi besaran pokok.",
            formula = "[v] = L T⁻¹   |   [F] = M L T⁻²   |   [E] = M L² T⁻²",
            keyPoint = "Analisis dimensi berguna untuk menguji kebenaran suatu persamaan fisika.",
            exampleDetail = "Dimensi Daya (P = Usaha / Waktu) = (M L² T⁻²) / T = M L² T⁻³.",
            estimatedMinutes = 7,
            simulationUrl = "https://phet.colorado.edu/in/simulations/filter?subjects=physics"
        ),
        PhysicsSubChapter(
            id = "x_1_2",
            classLevel = ClassLevel.X,
            chapterId = "x_bab1",
            chapterTitle = "Bab 1: Pengukuran & Besaran",
            title = "1.2 Jangka Sorong, Mikrometer & Angka Penting",
            summary = "Membaca skala utama & nonius dengan ketelitian hingga 0,01 mm.",
            contentBody = "Jangka sorong memiliki ketelitian 0,1 mm (atau 0,05 mm / 0,02 mm), cocok untuk mengukur diameter dalam, luar, dan kedalaman. Mikrometer sekrup memiliki ketelitian lebih tinggi yaitu 0,01 mm untuk benda tipis seperti ketebalan pelat atau kawat.",
            formula = "Hasil = Skala Utama + (Skala Nonius × Nilai Skala Terkecil)",
            keyPoint = "Pada jangka sorong (ketelitian 0,01 cm), baca garis nonius yang tepat berimpit lurus dengan skala utama.",
            exampleDetail = "Skala utama = 2,3 cm dan garis nonius ke-4 berimpit → Hasil = 2,3 + (4 × 0,01) = 2,34 cm.",
            estimatedMinutes = 8,
            widgetType = InteractiveWidgetType.VERNIER_CALIPER_SIM
        ),
        PhysicsSubChapter(
            id = "x_2_1",
            classLevel = ClassLevel.X,
            chapterId = "x_bab2",
            chapterTitle = "Bab 2: Gerak Lurus (Kinematika)",
            title = "2.1 Jarak, Perpindahan & Gerak Lurus Beraturan",
            summary = "Membedakan besaran skalar jarak dengan besaran vektor perpindahan pada GLB.",
            contentBody = "Jarak adalah panjang seluruh lintasan yang ditempuh (skalar), sedangkan perpindahan adalah perubahan posisi dari titik awal ke titik akhir (vektor). Pada Gerak Lurus Beraturan (GLB), benda bergerak pada lintasan lurus dengan kecepatan tetap (percepatan a = 0).",
            formula = "s = v × t   (v konstan, a = 0)",
            keyPoint = "Jika benda bergerak lalu kembali ke titik asal, perpindahannya nol meskipun jaraknya tidak nol.",
            exampleDetail = "Mobil melaju konstan 20 m/s selama 15 detik menempuh jarak s = 20 × 15 = 300 meter.",
            estimatedMinutes = 6
        ),
        PhysicsSubChapter(
            id = "x_2_2",
            classLevel = ClassLevel.X,
            chapterId = "x_bab2",
            chapterTitle = "Bab 2: Gerak Lurus (Kinematika)",
            title = "2.2 Percepatan & GLBB",
            summary = "Menganalisis gerak benda dengan percepatan tetap dan gerak jatuh bebas.",
            contentBody = "Pada Gerak Lurus Berubah Beraturan (GLBB), kecepatan benda berubah secara teratur setiap detiknya karena percepatan (a) bernilai konstan. Gerak jatuh bebas merupakan contoh GLBB vertikal dengan kecepatan awal v₀ = 0 dan percepatan gravitasi g ≈ 10 m/s².",
            formula = "vₜ = v₀ + a·t   |   s = v₀·t + ½·a·t²   |   vₜ² = v₀² + 2·a·s",
            keyPoint = "Luas di bawah grafik kecepatan terhadap waktu (v–t) menyatakan jarak atau perpindahan benda.",
            exampleDetail = "Benda bergerak dari diam (v₀ = 0) dengan a = 4 m/s² selama 5 s: s = 0 + ½(4)(5²) = 50 m.",
            estimatedMinutes = 9,
            widgetType = InteractiveWidgetType.KINEMATICS_GLBB_SIM,
            simulationUrl = "https://phet.colorado.edu/sims/html/projectile-motion/latest/projectile-motion_all.html"
        ),
        PhysicsSubChapter(
            id = "x_3_1",
            classLevel = ClassLevel.X,
            chapterId = "x_bab3",
            chapterTitle = "Bab 3: Dinamika & Hukum Newton",
            title = "3.1 Hukum I, II & III Newton",
            summary = "Memahami inersia, hubungan gaya-massa-percepatan, dan pasangan aksi-reaksi.",
            contentBody = "Hukum I Newton (ΣF = 0) menjelaskan kelembaman benda. Hukum II Newton menyatakan percepatan sebanding dengan resultan gaya dan berbanding terbalik dengan massa (a = ΣF / m). Hukum III Newton menyatakan gaya aksi dan reaksi selalu sama besar, berlawanan arah, dan bekerja pada dua benda berbeda.",
            formula = "ΣF = m × a   |   F_aksi = -F_reaksi",
            keyPoint = "Gaya aksi dan reaksi TIDAK saling meniadakan karena bekerja pada dua benda yang berlainan.",
            exampleDetail = "Balok 5 kg ditarik gaya 25 N pada lantai licin mengalami percepatan a = 25 / 5 = 5 m/s².",
            estimatedMinutes = 9,
            widgetType = InteractiveWidgetType.NEWTON_FORCE_SIM,
            simulationUrl = "https://phet.colorado.edu/sims/html/forces-and-motion-basics/latest/forces-and-motion-basics_all.html"
        ),
        PhysicsSubChapter(
            id = "x_3_2",
            classLevel = ClassLevel.X,
            chapterId = "x_bab3",
            chapterTitle = "Bab 3: Dinamika & Hukum Newton",
            title = "3.2 Gaya Normal & Gaya Gesek",
            summary = "Menghitung gaya gesek statis dan kinetis pada bidang datar maupun miring.",
            contentBody = "Gaya normal (N) selalu tegak lurus terhadap bidang sentuh. Gaya gesek melawan arah kecenderungan gerak benda, terdiri atas gaya gesek statis (fₛ) saat benda belum bergerak dan gaya gesek kinetis (fₖ) saat benda sudah meluncur.",
            formula = "fₛ(maks) = μₛ × N   |   fₖ = μₖ × N   |   w = m × g",
            keyPoint = "Koefisien gesek statis (μₛ) selalu lebih besar daripada koefisien gesek kinetis (μₖ).",
            exampleDetail = "Balok 4 kg (g = 10 m/s²) di lantai datar dengan μₖ = 0,2 memiliki gaya gesek fₖ = 0,2 × 40 = 8 N.",
            estimatedMinutes = 8
        ),

        // --- KELAS XI ---
        PhysicsSubChapter(
            id = "xi_1_1",
            classLevel = ClassLevel.XI,
            chapterId = "xi_bab1",
            chapterTitle = "Bab 1: Usaha, Energi & Daya",
            title = "1.1 Usaha, Energi Kinetik & Potensial",
            summary = "Menghitung usaha oleh gaya membentuk sudut serta perubahan energi kinetik.",
            contentBody = "Usaha (W) terjadi jika gaya menyebabkan perpindahan searah komponen gaya tersebut. Energi kinetik dimiliki benda yang bergerak (Ek = ½mv²), sedangkan energi potensial gravitasi bergantung pada ketinggian benda (Ep = mgh).",
            formula = "W = F · s · cos(θ)   |   Ek = ½ m v²   |   Ep = m g h",
            keyPoint = "Teorema Usaha-Energi: Usaha total sama dengan perubahan energi kinetik (W = ΔEk).",
            exampleDetail = "Gaya 20 N mendorong benda sejauh 5 m searah perpindahan melakukan usaha W = 20 × 5 = 100 Joule.",
            estimatedMinutes = 8,
            simulationUrl = "https://phet.colorado.edu/sims/html/energy-skate-park-basics/latest/energy-skate-park-basics_all.html"
        ),
        PhysicsSubChapter(
            id = "xi_1_2",
            classLevel = ClassLevel.XI,
            chapterId = "xi_bab1",
            chapterTitle = "Bab 1: Usaha, Energi & Daya",
            title = "1.2 Kekekalan Energi Mekanik & Daya",
            summary = "Menerapkan kekekalan energi mekanik tanpa gesekan dan konsep daya listrik/mekanik.",
            contentBody = "Jika hanya gaya konservatif (seperti gravitasi) yang bekerja, jumlah energi potensial dan kinetik (Energi Mekanik) selalu konstan di setiap titik lintasan. Daya (P) adalah laju dilakukannya usaha tiap satuan waktu (Watt).",
            formula = "Em = Ep₁ + Ek₁ = Ep₂ + Ek₂   |   P = W / t = F · v",
            keyPoint = "Di titik tertinggi gerak vertikal, seluruh energi berubah menjadi energi potensial (Ek = 0).",
            exampleDetail = "Benda jatuh dari ketinggian 5 m (g = 10 m/s²) menyentuh tanah dengan v = √(2gh) = √100 = 10 m/s.",
            estimatedMinutes = 8
        ),
        PhysicsSubChapter(
            id = "xi_2_1",
            classLevel = ClassLevel.XI,
            chapterId = "xi_bab2",
            chapterTitle = "Bab 2: Fluida Statis & Dinamis",
            title = "2.1 Tekanan Hidrostatis & Hukum Pascal",
            summary = "Eksplorasi tekanan zat cair terhadap kedalaman dan prinsip dongkrak hidrolik.",
            contentBody = "Tekanan hidrostatis bergantung pada massa jenis fluida (ρ), percepatan gravitasi (g), dan kedalaman (h) dari permukaan. Hukum Pascal menyatakan tekanan yang diberikan pada fluida dalam ruang tertutup diteruskan sama besar ke segala arah.",
            formula = "P_h = ρ · g · h   |   F₁ / A₁ = F₂ / A₂",
            keyPoint = "Tekanan hidrostatis TIDAK bergantung pada bentuk wadah, hanya pada kedalaman vertikal!",
            exampleDetail = "Pada kedalaman 2 m di air (ρ = 1000 kg/m³, g = 10 m/s²), P_h = 1000 × 10 × 2 = 20.000 Pa.",
            estimatedMinutes = 9,
            widgetType = InteractiveWidgetType.HYDROSTATIC_PRESSURE_SIM,
            simulationUrl = "https://phet.colorado.edu/sims/html/under-pressure/latest/under-pressure_all.html"
        ),
        PhysicsSubChapter(
            id = "xi_2_2",
            classLevel = ClassLevel.XI,
            chapterId = "xi_bab2",
            chapterTitle = "Bab 2: Fluida Statis & Dinamis",
            title = "2.2 Hukum Archimedes & Asas Bernoulli",
            summary = "Memahami gaya apung serta hubungan kelajuan aliran dengan tekanan fluida.",
            contentBody = "Hukum Archimedes menyatakan benda yang dicelupkan ke fluida mendapat gaya ke atas sebesar berat fluida yang dipindahkan. Asas Bernoulli pada fluida dinamis menjelaskan bahwa di tempat fluida mengalir lebih cepat, tekanannya menjadi lebih kecil (prinsip gaya angkat sayap pesawat).",
            formula = "F_A = ρ_f · g · V_celup   |   P + ½ρv² + ρgh = konstan",
            keyPoint = "Gaya angkat sayap pesawat terjadi karena laju udara di atas sayap lebih besar sehingga tekanannya lebih kecil.",
            exampleDetail = "Volume benda tercelup 0,02 m³ di air (ρ = 1000 kg/m³) mendapat gaya apung F_A = 1000 × 10 × 0,02 = 200 N.",
            estimatedMinutes = 9
        ),
        PhysicsSubChapter(
            id = "xi_3_1",
            classLevel = ClassLevel.XI,
            chapterId = "xi_bab3",
            chapterTitle = "Bab 3: Gelombang & Bunyi",
            title = "3.1 Besaran Gelombang & Cepat Rambat",
            summary = "Mengamati amplitudo, panjang gelombang (λ), frekuensi, dan cepat rambat gelombang.",
            contentBody = "Gelombang adalah getaran yang merambat membawa energi. Gelombang transversal memiliki arah getar tegak lurus arah rambat (puncak dan lembah), sedangkan gelombang longitudinal sejajar arah rambat (rapatan dan regangan).",
            formula = "v = λ × f = λ / T   |   f = 1 / T",
            keyPoint = "Frekuensi gelombang bergantung pada sumber getar, sedangkan cepat rambat bergantung pada medium.",
            exampleDetail = "Gelombang dengan panjang gelombang 2 m dan frekuensi 15 Hz merambat dengan laju v = 2 × 15 = 30 m/s.",
            estimatedMinutes = 8,
            widgetType = InteractiveWidgetType.WAVE_OSCILLATION_SIM,
            simulationUrl = "https://phet.colorado.edu/sims/html/wave-on-a-string/latest/wave-on-a-string_all.html"
        ),
        PhysicsSubChapter(
            id = "xi_3_2",
            classLevel = ClassLevel.XI,
            chapterId = "xi_bab3",
            chapterTitle = "Bab 3: Gelombang & Bunyi",
            title = "3.2 Efek Doppler & Taraf Intensitas",
            summary = "Perubahan frekuensi bunyi akibat gerak relatif sumber dan pendengar.",
            contentBody = "Efek Doppler terjadi ketika pendengar dan/atau sumber bunyi bergerak relatif sehingga frekuensi yang terdengar berbeda dari frekuensi aslinya. Taraf intensitas bunyi diukur dalam desibel (dB) dengan skala logaritmik.",
            formula = "f_p = ((v ± v_p) / (v ± v_s)) × f_s   |   TI = 10 log(I / I₀)",
            keyPoint = "Pendengar mendekati sumber → +v_p; Sumber mendekati pendengar → -v_s (frekuensi terdengar lebih tinggi).",
            exampleDetail = "Sirene ambulans terdengar lebih nyaring/tinggi nadanya saat mendekat, lalu merendah saat menjauh.",
            estimatedMinutes = 8
        ),

        // --- KELAS XII ---
        PhysicsSubChapter(
            id = "xii_1_1",
            classLevel = ClassLevel.XII,
            chapterId = "xii_bab1",
            chapterTitle = "Bab 1: Listrik Statis & Dinamis",
            title = "1.1 Hukum Coulomb & Medan Listrik",
            summary = "Menghitung gaya elektrostatik antar dua muatan titik dan kuat medan listrik.",
            contentBody = "Muatan listrik sejenis tolak-menolak dan berlawanan jenis tarik-menarik dengan besar gaya sebanding perkalian kedua muatan dan berbanding terbalik kuadrat jaraknya. Ruang di sekitar muatan yang masih dipengaruhi gaya listrik disebut medan listrik.",
            formula = "F = k · |q₁ · q₂| / r²   |   E = k · q / r²   (k = 9×10⁹ N·m²/C²)",
            keyPoint = "Jika jarak dua muatan diperbesar 2 kali lipat, gaya Coulomb berkurang menjadi 1/4 kali semula.",
            exampleDetail = "Arah medan listrik menjauhi muatan positif (+) dan menuju muatan negatif (-).",
            estimatedMinutes = 8,
            simulationUrl = "https://phet.colorado.edu/sims/html/coulombs-law/latest/coulombs-law_all.html"
        ),
        PhysicsSubChapter(
            id = "xii_1_2",
            classLevel = ClassLevel.XII,
            chapterId = "xii_bab1",
            chapterTitle = "Bab 1: Listrik Statis & Dinamis",
            title = "1.2 Hukum Ohm & Rangkaian Seri-Paralel",
            summary = "Menganalisis arus, tegangan, hambatan pengganti, serta daya listrik.",
            contentBody = "Hukum Ohm menyatakan V = I × R. Pada rangkaian seri arus sama di setiap resistor, sedangkan pada rangkaian paralel tegangan sama di setiap cabang. Hukum I Kirchhoff menyatakan jumlah arus masuk titik cabang sama dengan arus keluar.",
            formula = "V = I × R   |   R_s = R₁ + R₂   |   1/R_p = 1/R₁ + 1/R₂   |   P = V × I",
            keyPoint = "Hambatan pengganti rangkaian paralel selalu lebih kecil daripada nilai resistor terkecilnya.",
            exampleDetail = "Dua resistor 6 Ω disusun paralel pada sumber 12 V menghasilkan R_p = 3 Ω dan arus total I = 4 A.",
            estimatedMinutes = 9,
            widgetType = InteractiveWidgetType.ELECTRIC_CIRCUIT_SIM,
            simulationUrl = "https://phet.colorado.edu/sims/html/circuit-construction-kit-dc/latest/circuit-construction-kit-dc_all.html"
        ),
        PhysicsSubChapter(
            id = "xii_2_1",
            classLevel = ClassLevel.XII,
            chapterId = "xii_bab2",
            chapterTitle = "Bab 2: Induksi Elektromagnetik",
            title = "2.1 Gaya Lorentz & Medan Magnet",
            summary = "Menentukan besar dan arah gaya magnetik pada kawat berarus dan muatan bergerak.",
            contentBody = "Kawat berarus listrik yang berada dalam medan magnetik mengalami Gaya Lorentz. Arah gaya ditentukan dengan kaidah tangan kanan: ibu jari sebagai arah arus (I), empat jari sebagai medan magnet (B), dan telapak tangan sebagai arah gaya (F).",
            formula = "F = B · I · L · sin(θ)   |   F = q · v · B · sin(θ)",
            keyPoint = "Jika muatan bergerak sejajar medan magnet (θ = 0°), gaya Lorentz yang dialaminya nol.",
            exampleDetail = "Kawat 0,5 m berarus 4 A tegak lurus medan 0,2 T mengalami gaya F = 0,2 × 4 × 0,5 = 0,4 N.",
            estimatedMinutes = 8
        ),
        PhysicsSubChapter(
            id = "xii_2_2",
            classLevel = ClassLevel.XII,
            chapterId = "xii_bab2",
            chapterTitle = "Bab 2: Induksi Elektromagnetik",
            title = "2.2 Hukum Faraday & Transformator",
            summary = "Memahami GGL induksi akibat perubahan fluks magnetik dan efisiensi trafo.",
            contentBody = "Perubahan fluks magnetik yang menembus kumparan menghasilkan GGL induksi (Hukum Faraday). Hukum Lenz menyatakan arus induksi selalu menentang penyebab perubahannya. Transformator memanfaatkan induksi untuk menaikkan (step-up) atau menurunkan (step-down) tegangan AC.",
            formula = "ε = -N (ΔΦ / Δt)   |   Vp / Vs = Np / Ns",
            keyPoint = "Transformator hanya bekerja pada arus bolak-balik (AC) karena membutuhkan perubahan fluks magnetik.",
            exampleDetail = "Trafo ideal Np = 500, Ns = 100 dengan Vp = 220 V menghasilkan tegangan sekunder Vs = 44 V (step-down).",
            estimatedMinutes = 8,
            simulationUrl = "https://phet.colorado.edu/sims/html/faradays-electromagnetic-lab/latest/faradays-electromagnetic-lab_all.html"
        ),
        PhysicsSubChapter(
            id = "xii_3_1",
            classLevel = ClassLevel.XII,
            chapterId = "xii_bab3",
            chapterTitle = "Bab 3: Fisika Modern & Inti",
            title = "3.1 Efek Fotolistrik & Foton",
            summary = "Memahami kuantisasi energi cahaya oleh Planck-Einstein dan fungsi kerja logam.",
            contentBody = "Efek fotolistrik membuktikan cahaya bersifat sebagai paket energi (foton) dengan energi E = h·f. Elektron hanya akan terlepas dari permukaan logam jika frekuensi cahaya datang melebihi frekuensi ambang (f₀) logam tersebut, terlepas dari seberapa terang intensitasnya.",
            formula = "Ek_maks = h·f - W₀   |   E = h·f = h·c / λ",
            keyPoint = "Menambah intensitas cahaya hanya memperbanyak jumlah elektron yang keluar, bukan energi kinetik maksimumnya.",
            exampleDetail = "Foton berenergi 4 eV mengenai logam dengan fungsi kerja 2,5 eV menghasilkan Ek_maks = 1,5 eV.",
            estimatedMinutes = 8,
            simulationUrl = "https://phet.colorado.edu/sims/html/photoelectric/latest/photoelectric_all.html"
        ),
        PhysicsSubChapter(
            id = "xii_3_2",
            classLevel = ClassLevel.XII,
            chapterId = "xii_bab3",
            chapterTitle = "Bab 3: Fisika Modern & Inti",
            title = "3.2 Radioaktivitas & Waktu Paruh",
            summary = "Menghitung sisa massa zat radioaktif setelah beberapa kali waktu paruh (T₁/₂).",
            contentBody = "Inti atom yang tidak stabil mengalami peluruhan spontan dengan memancarkan sinar alfa (α), beta (β), atau gamma (γ). Waktu paruh (T₁/₂) adalah selang waktu yang dibutuhkan agar jumlah inti radioaktif berkurang menjadi setengahnya.",
            formula = "N(t) = N₀ · (½)^(t / T₁/₂)",
            keyPoint = "Sinar gamma (γ) merupakan gelombang elektromagnetik berenergi tinggi tanpa massa dan tanpa muatan.",
            exampleDetail = "Zat 80 gram dengan waktu paruh 4 hari setelah 12 hari (3 kali waktu paruh) tersisa 80 × (1/2)³ = 10 gram.",
            estimatedMinutes = 7
        )
    )

    private val BAB_PREFIX_REGEX = Regex("""^\s*bab\s+(\d+)\s*[:.\-]?\s*(.*)$""", RegexOption.IGNORE_CASE)

    fun formatChapterTitle(chapterNumber: Int, rawTitle: String): String {
        val safeNum = chapterNumber.coerceIn(1, 99)
        val trimmed = rawTitle.trim()
        val cleanTitle = trimmed
            .replace(Regex("""^\s*bab\s+\d+\s*[:.\-]?\s*""", RegexOption.IGNORE_CASE), "")
            .trim()
        val finalTitle = cleanTitle.ifEmpty { trimmed }
        return if (finalTitle.isNotEmpty()) {
            "Bab $safeNum: $finalTitle".take(100)
        } else {
            ""
        }
    }

    fun extractChapterNumberAndTitle(fullTitle: String, fallbackNumber: Int = 1): Pair<Int, String> {
        val trimmed = fullTitle.trim()
        val match = BAB_PREFIX_REGEX.matchEntire(trimmed)
        return if (match != null) {
            val num = match.groupValues[1].toIntOrNull()?.coerceIn(1, 99) ?: fallbackNumber.coerceIn(1, 99)
            val title = match.groupValues[2].trim()
            num to title
        } else {
            fallbackNumber.coerceIn(1, 99) to trimmed
        }
    }

    fun normalizeImportedChapterTitle(rawTitle: String, fallbackNumber: Int = 1): String {
        val trimmed = rawTitle.trim()
        if (trimmed.isEmpty()) return ""
        val match = BAB_PREFIX_REGEX.matchEntire(trimmed)
        return if (match != null) {
            val num = match.groupValues[1].toIntOrNull()?.coerceIn(1, 99) ?: fallbackNumber.coerceIn(1, 99)
            val body = match.groupValues[2].trim()
            if (body.isNotEmpty()) "Bab $num: $body".take(100) else "Bab $num".take(100)
        } else {
            "Bab ${fallbackNumber.coerceIn(1, 99)}: $trimmed".take(100)
        }
    }

    fun chaptersForClass(
        level: ClassLevel,
        chapterTitleOverrides: Map<String, String> = emptyMap()
    ): List<PhysicsChapter> =
        chapters.filter { it.classLevel == level }.map { ch ->
            val override = chapterTitleOverrides[ch.id]?.trim().orEmpty()
            if (override.isNotEmpty()) ch.copy(title = override) else ch
        }

    private const val SUB_ORDER_KEY_PREFIX = "__suborder_"

    fun subOrderMapKey(level: ClassLevel): String = "$SUB_ORDER_KEY_PREFIX${level.code}"

    fun canonicalChapterOrderKey(
        level: ClassLevel,
        chapterTitle: String,
        chapterTitleOverrides: Map<String, String> = emptyMap()
    ): String {
        val normalized = chapterTitle.trim().lowercase()
        val matchedBuiltIn = chaptersForClass(level, chapterTitleOverrides)
            .firstOrNull { it.title.trim().lowercase() == normalized }
        return matchedBuiltIn?.id ?: normalized
    }

    fun decodeSubChapterOrders(raw: String?): Map<String, List<String>> {
        if (raw.isNullOrBlank()) return emptyMap()
        val result = linkedMapOf<String, List<String>>()
        raw.lineSequence().forEach { line ->
            val eq = line.indexOf('=')
            if (eq <= 0) return@forEach
            val encodedKey = line.substring(0, eq).trim()
            val idsPart = line.substring(eq + 1).trim()
            if (encodedKey.isEmpty() || idsPart.isEmpty()) return@forEach
            val decodedKey = runCatching {
                java.net.URLDecoder.decode(encodedKey, "UTF-8")
            }.getOrDefault(encodedKey)
            val ids = idsPart.split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            if (decodedKey.isNotEmpty() && ids.isNotEmpty()) {
                result[decodedKey] = ids
            }
        }
        return result
    }

    fun encodeSubChapterOrders(orders: Map<String, List<String>>): String =
        orders.entries
            .mapNotNull { (key, ids) ->
                val cleanKey = key.trim()
                val cleanIds = ids.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                if (cleanKey.isEmpty() || cleanIds.isEmpty()) null
                else {
                    val encodedKey = java.net.URLEncoder.encode(cleanKey, "UTF-8")
                    "$encodedKey=${cleanIds.joinToString(",")}"
                }
            }
            .joinToString("\n")

    fun applySubChapterOrderUpdate(
        overrides: Map<String, String>,
        level: ClassLevel,
        chapterOrderKey: String,
        orderedIds: List<String>
    ): Map<String, String> {
        val mapKey = subOrderMapKey(level)
        val updatedOverrides = overrides.toMutableMap()
        val orders = decodeSubChapterOrders(updatedOverrides[mapKey]).toMutableMap()
        val cleanIds = orderedIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val cleanChapterKey = chapterOrderKey.trim()
        if (cleanChapterKey.isNotEmpty()) {
            if (cleanIds.isEmpty()) {
                orders.remove(cleanChapterKey)
            } else {
                orders[cleanChapterKey] = cleanIds
            }
        }
        val encoded = encodeSubChapterOrders(orders)
        if (encoded.isBlank()) {
            updatedOverrides.remove(mapKey)
        } else {
            updatedOverrides[mapKey] = encoded
        }
        return updatedOverrides
    }

    fun migrateCustomChapterOrderKey(
        overrides: Map<String, String>,
        level: ClassLevel,
        oldTitle: String,
        newTitle: String
    ): Map<String, String> {
        val oldKey = oldTitle.trim().lowercase()
        val newKey = newTitle.trim().lowercase()
        if (oldKey.isEmpty() || newKey.isEmpty() || oldKey == newKey) return overrides
        val mapKey = subOrderMapKey(level)
        val orders = decodeSubChapterOrders(overrides[mapKey]).toMutableMap()
        val existing = orders.remove(oldKey) ?: return overrides
        orders[newKey] = existing
        val updatedOverrides = overrides.toMutableMap()
        val encoded = encodeSubChapterOrders(orders)
        if (encoded.isBlank()) updatedOverrides.remove(mapKey) else updatedOverrides[mapKey] = encoded
        return updatedOverrides
    }

    val systemSubChapterIds: Set<String> by lazy {
        subChapters.map { it.id }.toSet()
    }

    fun isSystemSubChapterId(id: String): Boolean = id in systemSubChapterIds

    fun hiddenSystemMaterialIdsFromOverrides(overrides: Map<String, String>): Set<String> =
        overrides[QuizExamConfig.OVERRIDE_HIDDEN_SYS_M_KEY]
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            .orEmpty()

    fun PhysicsSubChapter.toMaterialDoc(createdBy: String = "system"): PhysicsMaterialDoc =
        PhysicsMaterialDoc(
            id = id,
            classLevel = classLevel.code,
            chapterTitle = chapterTitle,
            subChapterTitle = title,
            summary = summary,
            contentBody = contentBody,
            formula = formula,
            imageUri = imageUri,
            videoUri = videoUri,
            simulationUrl = simulationUrl,
            estimatedMinutes = estimatedMinutes.coerceIn(1, 120).toLong(),
            createdBy = createdBy
        )

    fun mergeSubChapters(
        adminMaterials: List<PhysicsMaterialDoc>,
        chapterTitleOverrides: Map<String, String> = emptyMap()
    ): List<PhysicsSubChapter> {
        val hiddenIds = hiddenSystemMaterialIdsFromOverrides(chapterTitleOverrides)
        val adminById = adminMaterials.associateBy { it.id }
        val pureAdmin = adminMaterials
            .filter { it.id !in systemSubChapterIds }
            .map { it.toSubChapter() }

        val systemMerged = subChapters
            .filter { it.id !in hiddenIds }
            .map { sys ->
                val overrideChapterTitle = chapterTitleOverrides[sys.chapterId]?.trim().orEmpty()
                val effectiveSysChapterTitle = overrideChapterTitle.ifEmpty { sys.chapterTitle }
                val adminDoc = adminById[sys.id]
                if (adminDoc != null) {
                    val docLevel = ClassLevel.fromCode(adminDoc.classLevel)
                    val matchedBuiltInChapter = chaptersForClass(docLevel, chapterTitleOverrides)
                        .firstOrNull { it.title.trim().equals(adminDoc.chapterTitle.trim(), ignoreCase = true) }
                    val resolvedChapterId = matchedBuiltInChapter?.id
                        ?: if (
                            docLevel == sys.classLevel &&
                            effectiveSysChapterTitle.trim().equals(adminDoc.chapterTitle.trim(), ignoreCase = true)
                        ) {
                            sys.chapterId
                        } else {
                            "custom_${docLevel.code.lowercase()}_${adminDoc.chapterTitle.hashCode()}"
                        }
                    adminDoc.toSubChapter().copy(
                        chapterId = resolvedChapterId,
                        keyPoint = sys.keyPoint,
                        exampleDetail = sys.exampleDetail,
                        widgetType = sys.widgetType,
                        isCustomAdmin = false
                    )
                } else if (overrideChapterTitle.isNotEmpty()) {
                    sys.copy(chapterTitle = overrideChapterTitle)
                } else {
                    sys
                }
            }

        val combined = (systemMerged + pureAdmin).distinctBy { it.id }
        val hasAnyCustomOrder = ClassLevel.entries.any {
            !chapterTitleOverrides[subOrderMapKey(it)].isNullOrBlank()
        }
        if (!hasAnyCustomOrder) return combined

        val ordersByClass = ClassLevel.entries.associateWith { level ->
            decodeSubChapterOrders(chapterTitleOverrides[subOrderMapKey(level)])
        }
        val grouped = linkedMapOf<String, MutableList<PhysicsSubChapter>>()
        val groupKeyToOrderKey = mutableMapOf<String, Pair<ClassLevel, String>>()
        combined.forEach { sub ->
            val orderKey = canonicalChapterOrderKey(sub.classLevel, sub.chapterTitle, chapterTitleOverrides)
            val groupKey = "${sub.classLevel.code}|$orderKey"
            grouped.getOrPut(groupKey) { mutableListOf() }.add(sub)
            groupKeyToOrderKey.putIfAbsent(groupKey, sub.classLevel to orderKey)
        }

        return grouped.entries.flatMap { (groupKey, items) ->
            val (level, orderKey) = groupKeyToOrderKey[groupKey] ?: return@flatMap items
            val savedOrder = ordersByClass[level]?.get(orderKey).orEmpty()
            if (savedOrder.isEmpty()) {
                items
            } else {
                val rankMap = savedOrder.withIndex().associate { (idx, id) -> id to idx }
                items.withIndex()
                    .sortedWith(
                        compareBy(
                            { rankMap[it.value.id] ?: Int.MAX_VALUE },
                            { it.index }
                        )
                    )
                    .map { it.value }
            }
        }
    }

    fun mergedMaterialDocs(
        adminDocs: List<PhysicsMaterialDoc>,
        overrides: Map<String, String> = emptyMap()
    ): List<PhysicsMaterialDoc> {
        val mergedSubs = mergeSubChapters(adminDocs, overrides)
        val adminById = adminDocs.associateBy { it.id }
        return mergedSubs.map { sub ->
            adminById[sub.id]?.copy(chapterTitle = sub.chapterTitle)
                ?: sub.toMaterialDoc(createdBy = "system")
        }
    }

    fun chapterPackagesForClass(
        level: ClassLevel,
        adminMaterials: List<PhysicsMaterialDoc> = emptyList(),
        chapterTitleOverrides: Map<String, String> = emptyMap()
    ): List<UlanganChapterPackage> {
        val mergedSubs = mergeSubChapters(adminMaterials, chapterTitleOverrides)
            .filter { it.classLevel == level }
        val builtInChapters = chaptersForClass(level, chapterTitleOverrides).associateBy { it.id }

        val grouped = linkedMapOf<String, MutableList<PhysicsSubChapter>>()
        mergedSubs.forEach { sub ->
            val orderKey = canonicalChapterOrderKey(level, sub.chapterTitle, chapterTitleOverrides)
            grouped.getOrPut(orderKey) { mutableListOf() }.add(sub)
        }

        return grouped.entries.map { (orderKey, subs) ->
            val builtIn = builtInChapters[orderKey]
            val title = builtIn?.title ?: subs.first().chapterTitle
            val desc = builtIn?.description ?: "${subs.size} sub bab materi fisika"
            val pkgKey = if (builtIn != null) {
                "bab_${level.code}_${builtIn.id}"
            } else {
                "bab_${level.code}_c_${orderKey.hashCode().toUInt().toString(16)}"
            }
            UlanganChapterPackage(
                packageKey = pkgKey,
                classLevel = level,
                chapterOrderKey = orderKey,
                chapterTitle = title,
                description = desc,
                subChapterIds = subs.map { it.id }.toSet(),
                chapterIds = (subs.map { it.chapterId } + listOfNotNull(builtIn?.id)).toSet(),
                isBuiltIn = builtIn != null
            )
        }
    }

    fun subChaptersForChapter(chapterId: String): List<PhysicsSubChapter> =
        subChapters.filter { it.chapterId == chapterId }

    fun getSubChapter(id: String): PhysicsSubChapter? =
        subChapters.firstOrNull { it.id == id }
}
