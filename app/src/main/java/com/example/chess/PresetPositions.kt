package com.example.chess

data class PresetPosition(
    val id: String,
    val title: String,
    val subtitle: String,
    val fen: String
)

object PresetPositions {
    val ALL = listOf(
        PresetPosition(
            id = "start",
            title = "Starting Position",
            subtitle = "Standard chess game",
            fen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        ),
        PresetPosition(
            id = "mate_in_2",
            title = "Back-Rank Mate in 2",
            subtitle = "Test Fast Checkmate 100%",
            fen = "6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1"
        ),
        PresetPosition(
            id = "queen_sac_mate",
            title = "Smothered Attack",
            subtitle = "Test Aggressive & Tactical finding",
            fen = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"
        ),
        PresetPosition(
            id = "sicilian_attack",
            title = "Sicilian Najdorf",
            subtitle = "Sharp tactical middlegame",
            fen = "r1bq1rk1/1p2bppp/p1np1n2/4p3/4P3/1NN1BP2/PPPQ2PP/R3KB1R w KQ - 2 10"
        ),
        PresetPosition(
            id = "fork_tactic",
            title = "Knight Fork Tactic",
            subtitle = "Classic tactical puzzle",
            fen = "r1b1k2r/pppp1ppp/2n2n2/4p3/1bB1P3/2N2N2/PPPP1PPP/R1BQK2R w KQkq - 4 5"
        ),
        PresetPosition(
            id = "endgame",
            title = "Rook & Pawn Endgame",
            subtitle = "Precision conversion",
            fen = "8/5pk1/6p1/3R4/8/6P1/5PK1/4r3 w - - 0 1"
        )
    )
}
