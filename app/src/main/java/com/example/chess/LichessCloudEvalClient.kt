package com.example.chess

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Optional Lichess Cloud Eval API client (https://lichess.org/api/cloud-eval).
 * Returns high-depth cached Stockfish evaluations when available online,
 * converting White-perspective scores to side-to-move perspective.
 */
class LichessCloudEvalClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(1500, TimeUnit.MILLISECONDS)
        .readTimeout(1800, TimeUnit.MILLISECONDS)
        .build()
) {
    suspend fun fetchCloudEval(
        fen: String,
        turn: Char,
        multiPv: Int
    ): SearchOutput? = withContext(Dispatchers.IO) {
        try {
            val encoded = URLEncoder.encode(fen, "UTF-8")
            val mpv = multiPv.coerceIn(1, 5)
            val url = "https://lichess.org/api/cloud-eval?fen=$encoded&multiPv=$mpv"
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "ChessHelperAndroid/2.1")
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string() ?: return@withContext null
                val json = JSONObject(body)
                val pvs = json.optJSONArray("pvs") ?: return@withContext null
                if (pvs.length() == 0) return@withContext null
                val depth = json.optInt("depth", 0)
                val sign = if (turn == 'w') 1 else -1

                val candidates = ArrayList<HumanLikeEngine.EngineCandidate>(pvs.length())
                for (i in 0 until pvs.length()) {
                    val item = pvs.optJSONObject(i) ?: continue
                    val movesStr = item.optString("moves", "").trim()
                    if (movesStr.isEmpty()) continue
                    val pv = movesStr.split(Regex("\\s+"))
                    val move = pv.firstOrNull() ?: continue
                    val hasMate = item.has("mate") && !item.isNull("mate")
                    val mate = if (hasMate) item.optInt("mate") * sign else null
                    val cp = if (!hasMate && item.has("cp") && !item.isNull("cp")) {
                        item.optInt("cp") * sign
                    } else null
                    candidates.add(
                        HumanLikeEngine.EngineCandidate(
                            move = move,
                            cp = cp,
                            mate = mate,
                            pv = pv,
                            depth = depth
                        )
                    )
                }
                if (candidates.isEmpty()) return@withContext null
                SearchOutput(
                    bestMove = candidates.first().move,
                    candidates = candidates,
                    depthReached = depth,
                    nodesSearched = 0L,
                    engineLabel = "Lichess Cloud"
                )
            }
        } catch (_: Exception) {
            null
        }
    }
}
