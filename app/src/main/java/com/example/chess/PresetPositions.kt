package com.example.chess

data class PresetPosition(
    val id: String,
    val titleEn: String,
    val subtitleEn: String,
    val titleAr: String,
    val subtitleAr: String,
    val fen: String
) {
    fun title(isArabic: Boolean): String = if (isArabic) titleAr else titleEn
    fun subtitle(isArabic: Boolean): String = if (isArabic) subtitleAr else subtitleEn
}

object PresetPositions {
    val ALL = listOf(
        PresetPosition(
            id = "start",
            titleEn = "Starting Position",
            subtitleEn = "Standard chess game",
            titleAr = "وضعية البداية",
            subtitleAr = "مباراة شطرنج قياسية",
            fen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        ),
        PresetPosition(
            id = "mate_in_2",
            titleEn = "Back-Rank Mate",
            subtitleEn = "Test Fast Checkmate 100%",
            titleAr = "كش مات الصف الخلفي",
            subtitleAr = "اختبر ميزة كش مات سريع 100%",
            fen = "6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1"
        ),
        PresetPosition(
            id = "queen_sac_mate",
            titleEn = "Scholar Attack",
            subtitleEn = "Test Aggressive & Tactical finding",
            titleAr = "هجوم تكتيكي مباشر",
            subtitleAr = "اختبر النمط الهجومي والتكتيك",
            fen = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"
        ),
        PresetPosition(
            id = "sicilian_attack",
            titleEn = "Sicilian Najdorf",
            subtitleEn = "Sharp tactical middlegame",
            titleAr = "الدفاع الصقلي نايدورف",
            subtitleAr = "وسط دور تكتيكي حاد",
            fen = "r1bq1rk1/1p2bppp/p1np1n2/4p3/4P3/1NN1BP2/PPPQ2PP/R3KB1R w KQ - 2 10"
        ),
        PresetPosition(
            id = "fork_tactic",
            titleEn = "Italian Middlegame",
            subtitleEn = "Classic tactical puzzle",
            titleAr = "الافتتاح الإيطالي",
            subtitleAr = "لغز تكتيكي كلاسيكي",
            fen = "r1b1k2r/pppp1ppp/2n2n2/4p3/1bB1P3/2N2N2/PPPP1PPP/R1BQK2R w KQkq - 4 5"
        ),
        PresetPosition(
            id = "endgame",
            titleEn = "Rook & Pawn Endgame",
            subtitleEn = "Precision conversion",
            titleAr = "نهاية رخ وبيادق",
            subtitleAr = "تحويل دقيق للأفضلية",
            fen = "8/5pk1/6p1/3R4/8/6P1/5PK1/4r3 w - - 0 1"
        )
    )
}
