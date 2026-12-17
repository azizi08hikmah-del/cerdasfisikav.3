package com.example.data

object QuestionBank {
    val allQuestions: List<PhysicsQuestion> = listOf(
        // ======================== KELAS X ========================
        PhysicsQuestion(
            id = "px_1",
            classLevel = ClassLevel.X,
            chapterId = "x_bab1",
            subChapterId = "x_1_1",
            topicTag = "Besaran & Dimensi",
            questionType = QuestionType.PILIHAN_GANDA,
            difficultyLevel = DifficultyLevel.MUDAH,
            points = 10,
            prompt = "Di antara kelompok besaran berikut, manakah yang seluruhnya merupakan besaran pokok dalam Sistem Internasional (SI)?",
            options = listOf(
                "Panjang, massa, waktu, dan suhu",
                "Kecepatan, massa, gaya, dan waktu",
                "Massa, usaha, daya, dan kuat arus",
                "Panjang, luas, volume, dan suhu",
                "Gaya, tekanan, momentum, dan intensitas cahaya"
            ),
            correctIndices = setOf(0),
            hint = "Ingat 7 besaran pokok SI: panjang, massa, waktu, suhu, kuat arus, intensitas cahaya, jumlah zat.",
            explanation = "Panjang, massa, waktu, dan suhu adalah 4 dari 7 besaran pokok SI."
        ),
        PhysicsQuestion(
            id = "px_2",
            classLevel = ClassLevel.X,
            chapterId = "x_bab1",
            subChapterId = "x_1_1",
            topicTag = "Besaran & Dimensi",
            questionType = QuestionType.KOMPLEKS,
            difficultyLevel = DifficultyLevel.SEDANG,
            points = 20,
            prompt = "Pilih 2 pernyataan yang BENAR mengenai besaran turunan dan dimensinya:",
            options = listOf(
                "Dimensi kecepatan adalah [L][T]⁻¹",
                "Dimensi gaya adalah [M][L][T]⁻²",
                "Usaha dan daya memiliki dimensi yang sama",
                "Massa jenis termasuk besaran pokok",
                "Momentum memiliki dimensi [M][L]²[T]⁻²"
            ),
            correctIndices = setOf(0, 1),
            hint = "Kecepatan = jarak/waktu dan Gaya = massa × percepatan.",
            explanation = "[v] = L/T = [L][T]⁻¹ dan [F] = M × L/T² = [M][L][T]⁻². Daya berbeda dimensi dengan usaha karena dibagi waktu."
        ),
        PhysicsQuestion(
            id = "px_3",
            classLevel = ClassLevel.X,
            chapterId = "x_bab1",
            subChapterId = "x_1_2",
            topicTag = "Alat Ukur Presisi",
            questionType = QuestionType.BENAR_SALAH,
            difficultyLevel = DifficultyLevel.MUDAH,
            points = 10,
            prompt = "Mikrometer sekrup memiliki ketelitian 0,01 mm sehingga lebih teliti daripada jangka sorong yang umumnya berketelitian 0,1 mm.",
            options = listOf("Benar", "Salah"),
            correctIndices = setOf(0),
            hint = "Bandingkan nilai skala terkecil (NST) kedua alat.",
            explanation = "Benar. NST mikrometer sekrup 0,01 mm (10 kali lebih teliti daripada jangka sorong 0,1 mm)."
        ),
        PhysicsQuestion(
            id = "px_4",
            classLevel = ClassLevel.X,
            chapterId = "x_bab1",
            subChapterId = "x_1_2",
            topicTag = "Angka Penting",
            questionType = QuestionType.PILIHAN_GANDA,
            difficultyLevel = DifficultyLevel.SEDANG,
            points = 20,
            prompt = "Hasil pengukuran panjang pelat adalah 12,5 cm dan lebarnya 2,0 cm. Menurut aturan angka penting, luas pelat tersebut adalah...",
            options = listOf("25 cm²", "25,0 cm²", "25,00 cm²", "20 cm²", "24,5 cm²"),
            correctIndices = setOf(0),
            hint = "Hasil perkalian mengikuti jumlah angka penting paling sedikit dari faktor pengalinya.",
            explanation = "12,5 (3 AP) × 2,0 (2 AP) = 25 (dibulatkan ke 2 angka penting)."
        ),
        PhysicsQuestion(
            id = "px_5",
            classLevel = ClassLevel.X,
            chapterId = "x_bab2",
            subChapterId = "x_2_1",
            topicTag = "Gerak Lurus (GLB)",
            questionType = QuestionType.PILIHAN_GANDA,
            difficultyLevel = DifficultyLevel.MUDAH,
            points = 10,
            prompt = "Sebuah sepeda bergerak lurus ke timur sejauh 80 m, lalu berbalik arah ke barat sejauh 30 m. Besar perpindahan sepeda adalah...",
            options = listOf("110 m ke timur", "50 m ke timur", "50 m ke barat", "30 m ke barat", "80 m ke timur"),
            correctIndices = setOf(1),
            hint = "Perpindahan hanya melihat posisi akhir dikurangi posisi awal.",
            explanation = "Perpindahan = +80 m - 30 m = +50 m (ke timur)."
        ),
        PhysicsQuestion(
            id = "px_6",
            classLevel = ClassLevel.X,
            chapterId = "x_bab2",
            subChapterId = "x_2_2",
            topicTag = "GLBB",
            questionType = QuestionType.PILIHAN_GANDA,
            difficultyLevel = DifficultyLevel.SEDANG,
            points = 20,
            prompt = "Sebuah mobil mula-mula bergerak dengan kecepatan 10 m/s, lalu dipercepat beraturan sebesar 2 m/s² selama 6 sekon. Jarak tempuh mobil tersebut adalah...",
            options = listOf("60 m", "72 m", "96 m", "108 m", "132 m"),
            correctIndices = setOf(2),
            hint = "Gunakan rumus s = v₀·t + ½·a·t².",
            explanation = "s = (10)(6) + ½(2)(6²) = 60 + 36 = 96 meter."
        ),
        PhysicsQuestion(
            id = "px_7",
            classLevel = ClassLevel.X,
            chapterId = "x_bab2",
            subChapterId = "x_2_2",
            topicTag = "GLBB",
            questionType = QuestionType.KOMPLEKS,
            difficultyLevel = DifficultyLevel.SULIT,
            points = 35,
            prompt = "Pilih 3 pernyataan yang BENAR tentang benda yang mengalami Gerak Jatuh Bebas (abaikan gesekan udara, g = 10 m/s²):",
            options = listOf(
                "Kecepatan awal benda nol (v₀ = 0)",
                "Percepatan benda tetap sebesar g = 10 m/s² ke bawah",
                "Benda bermassa lebih besar selalu jatuh lebih cepat",
                "Kecepatan benda bertambah 10 m/s setiap detik",
                "Energi kinetiknya berkurang selama jatuh"
            ),
            correctIndices = setOf(0, 1, 3),
            hint = "Dalam ruang hampa udara, percepatan gravitasi tidak bergantung pada massa benda.",
            explanation = "Pada gerak jatuh bebas: v₀ = 0, a = g = 10 m/s² konstan, dan kecepatan bertambah 10 m/s tiap detik."
        ),
        PhysicsQuestion(
            id = "px_8",
            classLevel = ClassLevel.X,
            chapterId = "x_bab3",
            subChapterId = "x_3_1",
            topicTag = "Hukum Newton",
            questionType = QuestionType.PILIHAN_GANDA,
            difficultyLevel = DifficultyLevel.MUDAH,
            points = 10,
            prompt = "Sebuah balok bermassa 6 kg berada di permukaan licin dan diberi gaya horizontal 24 N. Percepatan balok adalah...",
            options = listOf("0,25 m/s²", "4 m/s²", "18 m/s²", "30 m/s²", "144 m/s²"),
            correctIndices = setOf(1),
            hint = "Gunakan Hukum II Newton: a = F / m.",
            explanation = "a = 24 N / 6 kg = 4 m/s²."
        ),
        PhysicsQuestion(
            id = "px_9",
            classLevel = ClassLevel.X,
            chapterId = "x_bab3",
            subChapterId = "x_3_1",
            topicTag = "Hukum Newton",
            questionType = QuestionType.BENAR_SALAH,
            difficultyLevel = DifficultyLevel.SEDANG,
            points = 20,
            prompt = "Gaya aksi dan gaya reaksi pada Hukum III Newton bekerja pada satu benda yang sama sehingga resultannya selalu nol.",
            options = listOf("Benar", "Salah"),
            correctIndices = setOf(1),
            hint = "Perhatikan di benda mana masing-masing gaya bekerja.",
            explanation = "Salah. Gaya aksi dan reaksi selalu bekerja pada DUA benda yang berbeda sehingga tidak saling meniadakan."
        ),
        PhysicsQuestion(
            id = "px_10",
            classLevel = ClassLevel.X,
            chapterId = "x_bab3",
            subChapterId = "x_3_2",
            topicTag = "Gaya Gesek",
            questionType = QuestionType.PILIHAN_GANDA,
            difficultyLevel = DifficultyLevel.SULIT,
            points = 35,
            prompt = "Balok bermassa 5 kg (g = 10 m/s²) ditarik dengan gaya 30 N di lantai datar dengan koefisien gesek kinetis μₖ = 0,2. Percepatan balok adalah...",
            options = listOf("2 m/s²", "4 m/s²", "5 m/s²", "6 m/s²", "8 m/s²"),
            correctIndices = setOf(1),
            hint = "Hitung dulu gaya gesek fₖ = μₖ · m · g, lalu ΣF = F - fₖ.",
            explanation = "N = 50 N → fₖ = 0,2 × 50 = 10 N. ΣF = 30 - 10 = 20 N. a = 20 / 5 = 4 m/s²."
        ),

        // ======================== KELAS XI ========================
        PhysicsQuestion(
            id = "pxi_1",
            classLevel = ClassLevel.XI,
            chapterId = "xi_bab1",
            subChapterId = "xi_1_1",
            topicTag = "Usaha & Energi",
            questionType = QuestionType.PILIHAN_GANDA,
            difficultyLevel = DifficultyLevel.MUDAH,
            points = 10,
            prompt = "Gaya sebesar 40 N mendorong sebuah peti sehingga berpindah sejauh 5 meter searah gaya. Usaha yang dilakukan gaya tersebut adalah...",
            options = listOf("8 J", "35 J", "45 J", "200 J", "400 J"),
            correctIndices = setOf(3),
            hint = "W = F × s (karena θ = 0°, cos 0° = 1).",
            explanation = "W = 40 N × 5 m = 200 Joule."
        ),
        PhysicsQuestion(
            id = "pxi_2",
            classLevel = ClassLevel.XI,
            chapterId = "xi_bab1",
            subChapterId = "xi_1_1",
            topicTag = "Usaha & Energi",
            questionType = QuestionType.PILIHAN_GANDA,
            difficultyLevel = DifficultyLevel.SEDANG,
            points = 20,
            prompt = "Sebuah benda bermassa 4 kg bergerak dengan kecepatan 5 m/s. Besar energi kinetik benda tersebut adalah...",
            options = listOf("10 J", "20 J", "50 J", "100 J", "200 J"),
            correctIndices = setOf(2),
            hint = "Gunakan Ek = ½ · m · v².",
            explanation = "Ek = ½ × 4 × 5² = 2 × 25 = 50 Joule."
        ),
        PhysicsQuestion(
            id = "pxi_3",
            classLevel = ClassLevel.XI,
            chapterId = "xi_bab1",
            subChapterId = "xi_1_2",
            topicTag = "Kekekalan Energi",
            questionType = QuestionType.KOMPLEKS,
            difficultyLevel = DifficultyLevel.SULIT,
            points = 35,
            prompt = "Sebuah bola dilempar vertikal ke atas (gesekan udara diabaikan). Pilih 2 pernyataan yang BENAR:",
            options = listOf(
                "Energi mekanik bola di setiap ketinggian adalah tetap",
                "Di titik tertinggi, energi kinetik bola mencapai maksimum",
                "Saat naik, energi kinetik berubah menjadi energi potensial",
                "Di titik tertinggi, energi potensial bernilai nol",
                "Usaha gaya gravitasi selama bola naik bernilai positif"
            ),
            correctIndices = setOf(0, 2),
            hint = "Pada gerak tanpa gesekan, Em = Ep + Ek selalu kekal.",
            explanation = "Energi mekanik selalu konstan; saat naik kecepatan berkurang (Ek turun) sedangkan ketinggian naik (Ep bertambah)."
        ),
        PhysicsQuestion(
            id = "pxi_4",
            classLevel = ClassLevel.XI,
            chapterId = "xi_bab1",
            subChapterId = "xi_1_2",
            topicTag = "Kekekalan Energi",
            questionType = QuestionType.BENAR_SALAH,
            difficultyLevel = DifficultyLevel.MUDAH,
            points = 10,
            prompt = "Satuan internasional untuk daya adalah Watt, yang setara dengan 1 Joule per detik.",
            options = listOf("Benar", "Salah"),
            correctIndices = setOf(0),
            hint = "Ingat definisi daya P = W / t.",
            explanation = "Benar. Daya adalah laju usaha per satuan waktu (1 Watt = 1 J/s)."
        ),
        PhysicsQuestion(
            id = "pxi_5",
            classLevel = ClassLevel.XI,
            chapterId = "xi_bab2",
            subChapterId = "xi_2_1",
            topicTag = "Tekanan Hidrostatis",
            questionType = QuestionType.PILIHAN_GANDA,
            difficultyLevel = DifficultyLevel.MUDAH,
            points = 10,
            prompt = "Seekor ikan berenang pada kedalaman 3 meter di air tawar (ρ = 1000 kg/m³, g = 10 m/s²). Tekanan hidrostatis yang dialami ikan adalah...",
            options = listOf("3.000 Pa", "10.000 Pa", "30.000 Pa", "300.000 Pa", "1.030 Pa"),
            correctIndices = setOf(2),
            hint = "P_h = ρ · g · h.",
            explanation = "P_h = 1000 × 10 × 3 = 30.000 Pascal."
        ),
        PhysicsQuestion(
            id = "pxi_6",
            classLevel = ClassLevel.XI,
            chapterId = "xi_bab2",
            subChapterId = "xi_2_1",
            topicTag = "Hukum Pascal",
            questionType = QuestionType.PILIHAN_GANDA,
            difficultyLevel = DifficultyLevel.SEDANG,
            points = 20,
            prompt = "Dongkrak hidrolik memiliki luas penampang kecil 10 cm² dan penampang besar 200 cm². Jika gaya 50 N diberikan pada penampang kecil, beban maksimal yang dapat diangkat adalah...",
            options = listOf("100 N", "500 N", "1.000 N", "2.000 N", "10.000 N"),
            correctIndices = setOf(2),
            hint = "Gunakan Hukum Pascal: F₁/A₁ = F₂/A₂.",
            explanation = "F₂ = F₁ × (A₂ / A₁) = 50 × (200 / 10) = 50 × 20 = 1.000 N."
        ),
        PhysicsQuestion(
            id = "pxi_7",
            classLevel = ClassLevel.XI,
            chapterId = "xi_bab2",
            subChapterId = "xi_2_2",
            topicTag = "Fluida Dinamis",
            questionType = QuestionType.KOMPLEKS,
            difficultyLevel = DifficultyLevel.SULIT,
            points = 35,
            prompt = "Pilih 3 pernyataan yang BENAR mengenai Hukum Archimedes dan Asas Bernoulli:",
            options = listOf(
                "Gaya apung sebanding dengan volume benda yang tercelup dalam fluida",
                "Semakin cepat aliran fluida, tekanannya semakin kecil",
                "Sayap pesawat terangkat karena tekanan di atas sayap lebih besar",
                "Benda melayang jika massa jenis rata-ratanya sama dengan massa jenis fluida",
                "Tekanan hidrostatis bergantung pada luas dasar wadah"
            ),
            correctIndices = setOf(0, 1, 3),
            hint = "Ingat F_A = ρ_f g V_celup dan P + ½ρv² + ρgh = konstan.",
            explanation = "F_A bergantung pada V_celup, laju aliran tinggi bertekanan rendah, dan syarat melayang ρ_benda = ρ_fluida."
        ),
        PhysicsQuestion(
            id = "pxi_8",
            classLevel = ClassLevel.XI,
            chapterId = "xi_bab3",
            subChapterId = "xi_3_1",
            topicTag = "Gelombang Mekanik",
            questionType = QuestionType.PILIHAN_GANDA,
            difficultyLevel = DifficultyLevel.MUDAH,
            points = 10,
            prompt = "Suatu gelombang memiliki panjang gelombang 4 meter dan frekuensi 12 Hz. Cepat rambat gelombang tersebut adalah...",
            options = listOf("3 m/s", "8 m/s", "16 m/s", "48 m/s", "96 m/s"),
            correctIndices = setOf(3),
            hint = "v = λ × f.",
            explanation = "v = 4 m × 12 Hz = 48 m/s."
        ),
        PhysicsQuestion(
            id = "pxi_9",
            classLevel = ClassLevel.XI,
            chapterId = "xi_bab3",
            subChapterId = "xi_3_1",
            topicTag = "Gelombang Mekanik",
            questionType = QuestionType.BENAR_SALAH,
            difficultyLevel = DifficultyLevel.MUDAH,
            points = 10,
            prompt = "Gelombang bunyi di udara merambat sebagai gelombang longitudinal berupa rapatan dan regangan.",
            options = listOf("Benar", "Salah"),
            correctIndices = setOf(0),
            hint = "Bagaimana arah getar molekul udara saat bunyi merambat?",
            explanation = "Benar. Bunyi di udara merambat sejajar arah getarnya sehingga termasuk gelombang longitudinal."
        ),
        PhysicsQuestion(
            id = "pxi_10",
            classLevel = ClassLevel.XI,
            chapterId = "xi_bab3",
            subChapterId = "xi_3_2",
            topicTag = "Efek Doppler",
            questionType = QuestionType.PILIHAN_GANDA,
            difficultyLevel = DifficultyLevel.SULIT,
            points = 35,
            prompt = "Sebuah mobil ambulans bergerak mendekati pendengar yang diam dengan kecepatan 20 m/s sambil membunyikan sirene 640 Hz. Jika cepat rambat bunyi di udara 340 m/s, frekuensi yang terdengar adalah...",
            options = listOf("600 Hz", "640 Hz", "680 Hz", "720 Hz", "580 Hz"),
            correctIndices = setOf(2),
            hint = "Sumber mendekat: gunakan -v_s di penyebut → f_p = (340 / (340 - 20)) × 640.",
            explanation = "f_p = (340 / 320) × 640 = 340 × 2 = 680 Hz."
        ),

        // ======================== KELAS XII ========================
        PhysicsQuestion(
            id = "pxii_1",
            classLevel = ClassLevel.XII,
            chapterId = "xii_bab1",
            subChapterId = "xii_1_1",
            topicTag = "Hukum Coulomb",
            questionType = QuestionType.PILIHAN_GANDA,
            difficultyLevel = DifficultyLevel.SEDANG,
            points = 20,
            prompt = "Dua muatan titik terpisah sejauh r saling tolak dengan gaya F. Jika jarak kedua muatan diubah menjadi 2r, maka gaya tolak-menolaknya menjadi...",
            options = listOf("4 F", "2 F", "½ F", "¼ F", "1/8 F"),
            correctIndices = setOf(3),
            hint = "Gaya Coulomb berbanding terbalik dengan kuadrat jarak (1/r²).",
            explanation = "Karena jarak menjadi 2 kali semula, F' = F / 2² = ¼ F."
        ),
        PhysicsQuestion(
            id = "pxii_2",
            classLevel = ClassLevel.XII,
            chapterId = "xii_bab1",
            subChapterId = "xii_1_2",
            topicTag = "Rangkaian Listrik",
            questionType = QuestionType.PILIHAN_GANDA,
            difficultyLevel = DifficultyLevel.MUDAH,
            points = 10,
            prompt = "Dua resistor 4 Ω dan 6 Ω disusun seri lalu dihubungkan ke baterai 20 V. Kuat arus yang mengalir dalam rangkaian adalah...",
            options = listOf("0,5 A", "1 A", "2 A", "5 A", "10 A"),
            correctIndices = setOf(2),
            hint = "Jumlahkan hambatan seri dulu, lalu I = V / R_total.",
            explanation = "R_total = 4 + 6 = 10 Ω. I = 20 V / 10 Ω = 2 Ampere."
        ),
        PhysicsQuestion(
            id = "pxii_3",
            classLevel = ClassLevel.XII,
            chapterId = "xii_bab1",
            subChapterId = "xii_1_2",
            topicTag = "Rangkaian Listrik",
            questionType = QuestionType.KOMPLEKS,
            difficultyLevel = DifficultyLevel.SEDANG,
            points = 20,
            prompt = "Pilih 2 sifat yang BENAR tentang rangkaian hambatan paralel:",
            options = listOf(
                "Beda potensial (tegangan) pada setiap cabang bernilai sama",
                "Hambatan pengganti selalu lebih kecil dari hambatan terkecil",
                "Kuat arus pada semua cabang pasti sama meskipun nilai R berbeda",
                "Jika satu cabang diputus, seluruh cabang lain ikut padam",
                "Hambatan pengganti adalah penjumlahan langsung R₁ + R₂"
            ),
            correctIndices = setOf(0, 1),
            hint = "Ingat instalasi listrik di rumah menggunakan rangkaian paralel.",
            explanation = "Pada rangkaian paralel, tegangan antar cabang sama dan 1/Rp = 1/R₁ + 1/R₂ membuat Rp lebih kecil."
        ),
        PhysicsQuestion(
            id = "pxii_4",
            classLevel = ClassLevel.XII,
            chapterId = "xii_bab2",
            subChapterId = "xii_2_1",
            topicTag = "Gaya Lorentz",
            questionType = QuestionType.PILIHAN_GANDA,
            difficultyLevel = DifficultyLevel.SEDANG,
            points = 20,
            prompt = "Kawat sepanjang 2 m berarus 5 A diletakkan tegak lurus dalam medan magnet homogen 0,4 Tesla. Besar gaya Lorentz yang bekerja pada kawat adalah...",
            options = listOf("0,4 N", "1 N", "2 N", "4 N", "10 N"),
            correctIndices = setOf(3),
            hint = "F = B · I · L · sin(90°).",
            explanation = "F = 0,4 × 5 × 2 × 1 = 4 Newton."
        ),
        PhysicsQuestion(
            id = "pxii_5",
            classLevel = ClassLevel.XII,
            chapterId = "xii_bab2",
            subChapterId = "xii_2_1",
            topicTag = "Gaya Lorentz",
            questionType = QuestionType.BENAR_SALAH,
            difficultyLevel = DifficultyLevel.MUDAH,
            points = 10,
            prompt = "Muatan listrik yang bergerak sejajar dengan arah garis medan magnet mengalami gaya Lorentz sebesar nol.",
            options = listOf("Benar", "Salah"),
            correctIndices = setOf(0),
            hint = "Sudut θ antara v dan B adalah 0° (sin 0° = 0).",
            explanation = "Benar. F = q v B sin(0°) = 0."
        ),
        PhysicsQuestion(
            id = "pxii_6",
            classLevel = ClassLevel.XII,
            chapterId = "xii_bab2",
            subChapterId = "xii_2_2",
            topicTag = "Transformator",
            questionType = QuestionType.PILIHAN_GANDA,
            difficultyLevel = DifficultyLevel.SEDANG,
            points = 20,
            prompt = "Sebuah transformator ideal memiliki lilitan primer 1.000 dan lilitan sekunder 250. Jika tegangan primer 220 V, tegangan keluarannya adalah...",
            options = listOf("25 V", "55 V", "110 V", "440 V", "880 V"),
            correctIndices = setOf(1),
            hint = "Gunakan perbandingan Vp / Vs = Np / Ns.",
            explanation = "Vs = Vp × (Ns / Np) = 220 × (250 / 1000) = 55 Volt."
        ),
        PhysicsQuestion(
            id = "pxii_7",
            classLevel = ClassLevel.XII,
            chapterId = "xii_bab2",
            subChapterId = "xii_2_2",
            topicTag = "Induksi Faraday",
            questionType = QuestionType.BENAR_SALAH,
            difficultyLevel = DifficultyLevel.SEDANG,
            points = 20,
            prompt = "Transformator dapat bekerja secara efektif apabila dihubungkan dengan sumber arus searah (DC) yang konstan.",
            options = listOf("Benar", "Salah"),
            correctIndices = setOf(1),
            hint = "Hukum Faraday membutuhkan PERUBAHAN fluks magnetik.",
            explanation = "Salah. Arus DC konstan tidak mengubah fluks magnetik sehingga trafo memerlukan arus bolak-balik (AC)."
        ),
        PhysicsQuestion(
            id = "pxii_8",
            classLevel = ClassLevel.XII,
            chapterId = "xii_bab3",
            subChapterId = "xii_3_1",
            topicTag = "Efek Fotolistrik",
            questionType = QuestionType.KOMPLEKS,
            difficultyLevel = DifficultyLevel.SULIT,
            points = 35,
            prompt = "Pilih 3 pernyataan yang BENAR mengenai peristiwa Efek Fotolistrik:",
            options = listOf(
                "Elektron lepas hanya jika frekuensi cahaya melampaui frekuensi ambang",
                "Energi foton berbanding lurus dengan frekuensinya (E = hf)",
                "Menaikkan intensitas cahaya akan menaikkan energi kinetik maksimum elektron",
                "Energi kinetik maksimum elektron sama dengan energi foton dikurangi fungsi kerja",
                "Efek fotolistrik membuktikan cahaya murni hanya bersifat gelombang"
            ),
            correctIndices = setOf(0, 1, 3),
            hint = "Ek_maks = hf - W₀ tidak bergantung pada intensitas cahaya.",
            explanation = "Efek fotolistrik bergantung pada frekuensi cahaya (E = hf ≥ W₀), intensitas hanya memengaruhi jumlah elektron."
        ),
        PhysicsQuestion(
            id = "pxii_9",
            classLevel = ClassLevel.XII,
            chapterId = "xii_bab3",
            subChapterId = "xii_3_2",
            topicTag = "Radioaktivitas",
            questionType = QuestionType.PILIHAN_GANDA,
            difficultyLevel = DifficultyLevel.SULIT,
            points = 35,
            prompt = "Suatu unsur radioaktif bermassa awal 64 gram memiliki waktu paruh 5 tahun. Setelah meluruh selama 15 tahun, massa unsur yang tersisa adalah...",
            options = listOf("32 gram", "16 gram", "8 gram", "4 gram", "2 gram"),
            correctIndices = setOf(2),
            hint = "15 tahun = 3 kali waktu paruh (15 / 5 = 3).",
            explanation = "N = 64 × (½)³ = 64 / 8 = 8 gram."
        ),
        PhysicsQuestion(
            id = "pxii_10",
            classLevel = ClassLevel.XII,
            chapterId = "xii_bab3",
            subChapterId = "xii_3_2",
            topicTag = "Radioaktivitas",
            questionType = QuestionType.PILIHAN_GANDA,
            difficultyLevel = DifficultyLevel.MUDAH,
            points = 10,
            prompt = "Radiasi nuklir yang berupa gelombang elektromagnetik berenergi tinggi, tidak bermuatan, dan memiliki daya tembus paling besar adalah...",
            options = listOf("Sinar Alfa (α)", "Sinar Beta (β)", "Sinar Gamma (γ)", "Partikel Proton", "Partikel Neutron"),
            correctIndices = setOf(2),
            hint = "Sinar ini tidak dibelokkan oleh medan magnet maupun medan listrik.",
            explanation = "Sinar Gamma (γ) adalah radiasi elektromagnetik netral dengan daya tembus tertinggi."
        ),

        // ======================== TAMBAHAN BANK SOAL (AGAR > 30 KARTU UNIK) ========================
        PhysicsQuestion(
            id = "px_11",
            classLevel = ClassLevel.X,
            chapterId = "x_bab2",
            subChapterId = "x_2_1",
            topicTag = "Gerak Lurus (GLB)",
            questionType = QuestionType.BENAR_SALAH,
            difficultyLevel = DifficultyLevel.MUDAH,
            points = 10,
            prompt = "Pada Gerak Lurus Beraturan (GLB), grafik jarak terhadap waktu (s–t) berbentuk garis lurus miring.",
            options = listOf("Benar", "Salah"),
            correctIndices = setOf(0),
            hint = "s = v · t adalah persamaan linear terhadap waktu.",
            explanation = "Benar. Karena s berbanding lurus dengan t, grafiknya berupa garis lurus dengan gradien sama dengan kecepatan."
        ),
        PhysicsQuestion(
            id = "pxi_11",
            classLevel = ClassLevel.XI,
            chapterId = "xi_bab2",
            subChapterId = "xi_2_2",
            topicTag = "Archimedes",
            questionType = QuestionType.PILIHAN_GANDA,
            difficultyLevel = DifficultyLevel.SEDANG,
            points = 20,
            prompt = "Sebuah balok bervolume 0,04 m³ tercelup seluruhnya di dalam air (ρ = 1000 kg/m³, g = 10 m/s²). Besar gaya apung yang dialami balok adalah...",
            options = listOf("40 N", "100 N", "250 N", "400 N", "4.000 N"),
            correctIndices = setOf(3),
            hint = "F_A = ρ · g · V_celup.",
            explanation = "F_A = 1000 × 10 × 0,04 = 400 Newton."
        ),
        PhysicsQuestion(
            id = "pxii_11",
            classLevel = ClassLevel.XII,
            chapterId = "xii_bab1",
            subChapterId = "xii_1_2",
            topicTag = "Daya Listrik",
            questionType = QuestionType.PILIHAN_GANDA,
            difficultyLevel = DifficultyLevel.MUDAH,
            points = 10,
            prompt = "Sebuah lampu bertuliskan 220 V / 44 W menyala normal. Kuat arus yang mengalir melewati lampu tersebut adalah...",
            options = listOf("0,2 A", "0,5 A", "2 A", "5 A", "10 A"),
            correctIndices = setOf(0),
            hint = "Gunakan P = V × I → I = P / V.",
            explanation = "I = 44 W / 220 V = 0,2 Ampere."
        ),
        PhysicsQuestion(
            id = "px_12",
            classLevel = ClassLevel.X,
            chapterId = "x_bab3",
            subChapterId = "x_3_1",
            topicTag = "Hukum Newton",
            questionType = QuestionType.KOMPLEKS,
            difficultyLevel = DifficultyLevel.SEDANG,
            points = 20,
            prompt = "Pilih 2 contoh peristiwa yang merupakan penerapan Hukum I Newton (Kelembaman):",
            options = listOf(
                "Penumpang terdorong ke depan saat bus direm mendadak",
                "Kertas ditarik cepat di bawah gelas membuat gelas tetap diam",
                "Roket meluncur ke atas akibat dorongan gas ke bawah",
                "Meja beroda bergerak makin cepat saat didorong lebih kuat",
                "Bola memantul kembali setelah membentur dinding"
            ),
            correctIndices = setOf(0, 1),
            hint = "Kelembaman adalah kecenderungan benda mempertahankan keadaan diam atau gerak lurusnya.",
            explanation = "Penumpang terdorong saat direm dan gelas tetap diam saat kertas ditarik cepat adalah sifat inersia (Hukum I Newton)."
        ),
        PhysicsQuestion(
            id = "pxi_12",
            classLevel = ClassLevel.XI,
            chapterId = "xi_bab3",
            subChapterId = "xi_3_2",
            topicTag = "Taraf Intensitas",
            questionType = QuestionType.PILIHAN_GANDA,
            difficultyLevel = DifficultyLevel.SULIT,
            points = 35,
            prompt = "Taraf intensitas sebuah mesin jahit adalah 60 dB. Jika 10 mesin jahit identik dinyalakan bersamaan, taraf intensitas totalnya menjadi...",
            options = listOf("61 dB", "70 dB", "80 dB", "100 dB", "600 dB"),
            correctIndices = setOf(1),
            hint = "TI_n = TI₁ + 10 log(n).",
            explanation = "TI_10 = 60 + 10 log(10) = 60 + 10(1) = 70 dB."
        ),
        PhysicsQuestion(
            id = "pxii_12",
            classLevel = ClassLevel.XII,
            chapterId = "xii_bab1",
            subChapterId = "xii_1_1",
            topicTag = "Medan Listrik",
            questionType = QuestionType.BENAR_SALAH,
            difficultyLevel = DifficultyLevel.SEDANG,
            points = 20,
            prompt = "Garis gaya medan listrik selalu digambarkan keluar dari muatan positif dan masuk menuju muatan negatif.",
            options = listOf("Benar", "Salah"),
            correctIndices = setOf(0),
            hint = "Arah medan listrik didefinisikan sebagai arah gaya pada muatan uji positif.",
            explanation = "Benar. Muatan uji positif ditolak oleh muatan sumber positif (keluar) dan ditarik muatan negatif (masuk)."
        )
    )

    val systemQuestionIds: Set<String> by lazy { allQuestions.map { it.id }.toSet() }

    fun isSystemQuestionId(questionId: String): Boolean = questionId in systemQuestionIds

    fun PhysicsQuestion.toDoc(createdBy: String = "system"): PhysicsQuestionDoc = PhysicsQuestionDoc(
        id = id,
        classLevel = classLevel.code,
        chapterId = chapterId,
        subChapterId = subChapterId,
        questionType = questionType.firestoreValue,
        difficultyLevel = difficultyLevel.firestoreValue,
        points = points.toLong(),
        prompt = prompt,
        imageUri = imageUri,
        options = options,
        correctIndices = correctIndices.sorted().map { it.toLong() },
        hint = hint,
        explanation = explanation,
        createdBy = createdBy
    )

    fun hiddenSystemIdsFromOverrides(overrides: Map<String, String>): Set<String> =
        overrides[QuizExamConfig.OVERRIDE_HIDDEN_SYS_Q_KEY]
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            .orEmpty()

    fun mergedQuestionDocs(
        adminDocs: List<PhysicsQuestionDoc>,
        overrides: Map<String, String> = emptyMap()
    ): List<PhysicsQuestionDoc> {
        val hiddenIds = hiddenSystemIdsFromOverrides(overrides)
        val adminById = adminDocs.associateBy { it.id }
        val pureAdmin = adminDocs.filter { it.id !in systemQuestionIds }
        val systemMerged = allQuestions
            .filter { it.id !in hiddenIds }
            .map { sys -> adminById[sys.id] ?: sys.toDoc(createdBy = "system") }
        return pureAdmin + systemMerged
    }

    fun mergedQuestions(
        extra: List<PhysicsQuestion> = emptyList(),
        hiddenSystemIds: Set<String> = emptySet()
    ): List<PhysicsQuestion> {
        val extraById = extra.associateBy { it.id }
        val pureExtra = extra.filter { it.id !in systemQuestionIds }
        val systemMerged = allQuestions
            .filter { it.id !in hiddenSystemIds }
            .map { sys -> extraById[sys.id] ?: sys }
        return (pureExtra + systemMerged).distinctBy { it.id }
    }

    fun questionsForSubChapter(
        subChapterId: String,
        extra: List<PhysicsQuestion> = emptyList(),
        hiddenSystemIds: Set<String> = emptySet()
    ): List<PhysicsQuestion> =
        mergedQuestions(extra = extra, hiddenSystemIds = hiddenSystemIds)
            .filter { it.subChapterId == subChapterId }

    fun prepareQuestions(
        questions: List<PhysicsQuestion>,
        shuffleQuestions: Boolean = false,
        shuffleOptions: Boolean = false
    ): List<PhysicsQuestion> {
        val ordered = if (shuffleQuestions) questions.shuffled() else questions
        return ordered.map { q -> if (shuffleOptions) q.withShuffledOptions() else q }
    }

    fun questionsMatchingFilter(
        classLevel: ClassLevel? = null,
        chapterPackage: UlanganChapterPackage? = null,
        subChapterId: String? = null,
        extra: List<PhysicsQuestion> = emptyList(),
        hiddenSystemIds: Set<String> = emptySet()
    ): List<PhysicsQuestion> {
        val effectiveClassLevel = chapterPackage?.classLevel ?: classLevel
        val cleanSubId = subChapterId?.trim()?.takeIf { it.isNotEmpty() }
        return mergedQuestions(extra = extra, hiddenSystemIds = hiddenSystemIds).filter { q ->
            val matchesClass = effectiveClassLevel == null || q.classLevel == effectiveClassLevel
            val matchesChapter = chapterPackage == null ||
                q.subChapterId in chapterPackage.subChapterIds ||
                q.chapterId in chapterPackage.chapterIds
            val matchesSubChapter = cleanSubId == null || q.subChapterId == cleanSubId
            matchesClass && matchesChapter && matchesSubChapter
        }
    }

    fun quizDeck30(
        classLevel: ClassLevel? = null,
        chapterPackage: UlanganChapterPackage? = null,
        subChapterId: String? = null,
        cardCount: Int = 30,
        extra: List<PhysicsQuestion> = emptyList(),
        hiddenSystemIds: Set<String> = emptySet(),
        shuffleQuestions: Boolean = true,
        shuffleOptions: Boolean = false
    ): List<PhysicsQuestion> {
        val pool = questionsMatchingFilter(
            classLevel = classLevel,
            chapterPackage = chapterPackage,
            subChapterId = subChapterId,
            extra = extra,
            hiddenSystemIds = hiddenSystemIds
        )
        if (pool.isEmpty()) return emptyList()
        val result = mutableListOf<PhysicsQuestion>()
        var cycle = 0
        while (result.size < cardCount) {
            val batch = if (shuffleQuestions) pool.shuffled() else pool
            for (q in batch) {
                if (result.size >= cardCount) break
                val prepared = if (shuffleOptions) q.withShuffledOptions() else q
                result.add(prepared.copy(id = "${q.id}_c$cycle"))
            }
            cycle++
        }
        return result
    }

    fun countQuestionsForChapter(
        chapterPackage: UlanganChapterPackage,
        extra: List<PhysicsQuestion> = emptyList(),
        hiddenSystemIds: Set<String> = emptySet()
    ): Int = questionsForChapterPool(chapterPackage, extra, hiddenSystemIds).size

    fun questionsForChapterPool(
        chapterPackage: UlanganChapterPackage,
        extra: List<PhysicsQuestion> = emptyList(),
        hiddenSystemIds: Set<String> = emptySet()
    ): List<PhysicsQuestion> =
        mergedQuestions(extra = extra, hiddenSystemIds = hiddenSystemIds).filter { q ->
            q.classLevel == chapterPackage.classLevel &&
                (q.subChapterId in chapterPackage.subChapterIds || q.chapterId in chapterPackage.chapterIds)
        }

    fun questionsForChapterUlangan(
        chapterPackage: UlanganChapterPackage,
        limit: Int = 10,
        extra: List<PhysicsQuestion> = emptyList(),
        hiddenSystemIds: Set<String> = emptySet(),
        shuffleQuestions: Boolean = true,
        shuffleOptions: Boolean = false
    ): List<PhysicsQuestion> {
        val pool = questionsForChapterPool(chapterPackage, extra, hiddenSystemIds)
        val ordered = if (shuffleQuestions) pool.shuffled() else pool
        return ordered.take(limit.coerceAtLeast(1)).map { q ->
            if (shuffleOptions) q.withShuffledOptions() else q
        }
    }

    fun questionsForUlangan(
        classLevel: ClassLevel? = null,
        limit: Int = 10,
        extra: List<PhysicsQuestion> = emptyList(),
        hiddenSystemIds: Set<String> = emptySet(),
        shuffleQuestions: Boolean = true,
        shuffleOptions: Boolean = false
    ): List<PhysicsQuestion> {
        val pool = mergedQuestions(extra = extra, hiddenSystemIds = hiddenSystemIds).let { list ->
            if (classLevel == null) list else list.filter { it.classLevel == classLevel }
        }
        val ordered = if (shuffleQuestions) pool.shuffled() else pool
        return ordered.take(limit.coerceAtLeast(1)).map { q ->
            if (shuffleOptions) q.withShuffledOptions() else q
        }
    }
}
