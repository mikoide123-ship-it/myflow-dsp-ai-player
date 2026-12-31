package com.example.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Suite de Macrobenchmark para perfilar **MyFlow** en un dispositivo físico con Perfetto:
 *
 * 1. `coldStartup`: tiempo de arranque en frío hasta el primer cuadro de la portada animada.
 * 2. `playerAndLaserFrameTiming`: latencia de cuadros y jank (P50/P90/P95/P99) al entrar al
 *    reproductor y renderizar `LaserMeshVisualizer` ("Antigravity 3D") a 60–120 FPS.
 *
 * Nota: `TARGET_PACKAGE` apunta al `applicationId` actual en `app/build.gradle.kts`.
 * Si decides migrarlo a `com.albertrt.rtmusic`, actualiza esta constante y `benchmark/src/main/AndroidManifest.xml`.
 */
@RunWith(AndroidJUnit4::class)
class MyFlowMacrobenchmark {

  @get:Rule
  val benchmarkRule = MacrobenchmarkRule()

  @Test
  fun coldStartup() =
    benchmarkRule.measureRepeated(
      packageName = TARGET_PACKAGE,
      metrics = listOf(StartupTimingMetric()),
      compilationMode = CompilationMode.Partial(),
      iterations = 5,
      startupMode = StartupMode.COLD,
    ) {
      pressHome()
      startActivityAndWait()
    }

  @Test
  fun playerAndLaserFrameTiming() =
    benchmarkRule.measureRepeated(
      packageName = TARGET_PACKAGE,
      metrics = listOf(FrameTimingMetric()),
      compilationMode = CompilationMode.Partial(),
      iterations = 5,
      startupMode = StartupMode.WARM,
      setupBlock = {
        pressHome()
        startActivityAndWait()
        // Salir de la portada de bienvenida animada tocando el botón INICIAR
        device.wait(Until.hasObject(By.res(TARGET_PACKAGE, "welcome_start_button")), 5_000)
        val startBtn =
          device.findObject(By.res(TARGET_PACKAGE, "welcome_start_button"))
            ?: device.findObject(By.textContains("INICIAR"))
        startBtn?.click()
        device.waitForIdle()
      },
    ) {
      // Abrir la pantalla del reproductor donde corre LaserMeshVisualizer ("Antigravity 3D")
      val playerNav =
        device.findObject(By.res(TARGET_PACKAGE, "nav_player"))
          ?: device.findObject(By.textContains("Player"))
      playerNav?.click()
      device.waitForIdle()

      // Mantener la escena activa ~4 segundos para capturar frames continuos en Perfetto
      Thread.sleep(4_000)
    }

  companion object {
    const val TARGET_PACKAGE = "com.albertrt.rtmusic"
  }
}
