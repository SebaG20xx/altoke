package cl.sebag20xx.altoke

import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import androidx.lifecycle.compose.LifecycleStartEffect
import cl.sebag20xx.altoke.plataforma.PreferenciasIos
import cl.sebag20xx.altoke.ui.MetroApp
import cl.sebag20xx.altoke.ui.MetroTheme

/** Punto de entrada para Swift: `MainViewControllerKt.MainViewController()`. */
fun MainViewController() = ComposeUIViewController {
    val vm = remember { MainViewModel(PreferenciasIos()) { null } }
    // Como onStart/onStop de MainActivity: actualiza cada 30 s solo mientras la app está a la vista.
    LifecycleStartEffect(vm) {
        vm.iniciar()
        onStopOrDispose { vm.detener() }
    }
    MetroTheme { MetroApp(vm) }
}
