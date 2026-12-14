package com.example.data.audio

import com.example.model.Track
import com.example.model.TrackSource
import com.example.model.ViernesMixResult
import com.example.model.ViernesMood
import kotlin.math.abs

/**
 * Motor local sin conexión para el asistente DJ "Viernes".
 * Analiza estado de ánimo, BPM, energía estimada, género, favoritos e historial reciente
 * para ordenar automáticamente una mezcla coherente con transiciones crossfade.
 */
object ViernesDjEngine {

  fun buildSmartQueue(
    mood: ViernesMood,
    allTracks: List<Track>,
    offlineModeEnabled: Boolean,
  ): ViernesMixResult {
    val eligible =
      allTracks.filter { track ->
        if (offlineModeEnabled && track.source == TrackSource.STREAM) false else true
      }

    if (eligible.isEmpty()) {
      return ViernesMixResult(
        mood = mood,
        tracks = emptyList(),
        rationale = "No hay pistas disponibles en este momento para armar la mezcla.",
        averageBpm = 0,
      )
    }

    val now = System.currentTimeMillis()
    val scored =
      eligible.map { track ->
        val bpmDistance =
          when {
            track.bpm in mood.targetBpmRange -> 0f
            track.bpm < mood.targetBpmRange.first ->
              (mood.targetBpmRange.first - track.bpm).toFloat()
            else -> (track.bpm - mood.targetBpmRange.last).toFloat()
          }
        val bpmScore = (1f - (bpmDistance / 60f)).coerceIn(0f, 1f) * 0.40f
        val energyScore = (1f - abs(track.energy - mood.preferredEnergy)).coerceIn(0f, 1f) * 0.30f
        val genreAffinity = genreAffinityScore(mood, track) * 0.20f
        val favoriteBoost = if (track.isFavorite) 0.12f else 0f
        val recencyHours =
          if (track.lastPlayedAt > 0L) ((now - track.lastPlayedAt) / 3_600_000f) else 999f
        val freshnessPenalty = if (recencyHours < 1.5f) -0.08f else 0.04f

        val totalScore = bpmScore + energyScore + genreAffinity + favoriteBoost + freshnessPenalty
        track to totalScore
      }

    val topPool = scored.sortedByDescending { it.second }.map { it.first }

    // Ordenamiento progresivo estilo DJ: para Entrenar/Fiesta sube en intensidad,
    // para Concentración mantiene BPM estable, para Manejar genera onda fluida.
    val ordered =
      when (mood) {
        ViernesMood.WORKOUT,
        ViernesMood.PARTY -> topPool.sortedBy { it.bpm }
        ViernesMood.FOCUS -> topPool.sortedBy { abs(it.energy - mood.preferredEnergy) }
        ViernesMood.DRIVE -> {
          val ascending = topPool.sortedBy { it.bpm }
          val mid = ascending.size / 2
          ascending.take(mid) + ascending.drop(mid).reversed()
        }
      }

    val avgBpm =
      if (ordered.isNotEmpty()) ordered.map { it.bpm }.average().toInt() else 110

    val rationale =
      when (mood) {
        ViernesMood.WORKOUT ->
          "Viernes ordenó ${ordered.size} pistas con ascenso de ritmo hacia ${avgBpm} BPM, priorizando bajos intensos y transiciones rápidas."
        ViernesMood.DRIVE ->
          "Viernes diseñó una curva fluida de ${ordered.size} pistas (~${avgBpm} BPM) para mantener ritmo constante en carretera con crossfade suave."
        ViernesMood.FOCUS ->
          "Viernes seleccionó ${ordered.size} pistas de baja estridencia (~${avgBpm} BPM) para sostener concentración continua sin cambios bruscos."
        ViernesMood.PARTY ->
          "Viernes combinó tus favoritas y pistas de alta energía (${avgBpm} BPM promedio) listas para mezclar sin silencios."
      }

    return ViernesMixResult(
      mood = mood,
      tracks = ordered,
      rationale = rationale,
      averageBpm = avgBpm,
    )
  }

  private fun genreAffinityScore(mood: ViernesMood, track: Track): Float {
    val g = "${track.genre} ${track.title}".lowercase()
    return when (mood) {
      ViernesMood.WORKOUT ->
        if (g.contains("electr") || g.contains("bass") || g.contains("entren") ||
          g.contains("rock") || g.contains("synth")
        )
          1f
        else 0.35f
      ViernesMood.DRIVE ->
        if (g.contains("synth") || g.contains("regional") || g.contains("corrido") ||
          g.contains("rock") || g.contains("pop")
        )
          1f
        else 0.5f
      ViernesMood.FOCUS ->
        if (g.contains("ambient") || g.contains("concentr") || g.contains("binaural") ||
          g.contains("chill") || g.contains("acúst")
        )
          1f
        else 0.25f
      ViernesMood.PARTY ->
        if (g.contains("salsa") || g.contains("fiesta") || g.contains("electr") ||
          g.contains("corrido") || g.contains("clave")
        )
          1f
        else 0.45f
    }
  }
}
