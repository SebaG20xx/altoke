package cl.sebag20xx.altoke

import androidx.compose.ui.window.ComposeUIViewController
import cl.sebag20xx.altoke.plataforma.PreferenciasIos
import cl.sebag20xx.altoke.ui.MetroApp
import cl.sebag20xx.altoke.ui.MetroTheme

/** Punto de entrada para Swift: `MainViewControllerKt.MainViewController()`. */
fun MainViewController() = ComposeUIViewController {
    val vm = androidx.compose.runtime.remember { MainViewModel(PreferenciasIos()) { null } }
    MetroTheme { MetroApp(vm) }
}
