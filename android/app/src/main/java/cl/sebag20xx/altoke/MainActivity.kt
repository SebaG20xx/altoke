package cl.sebag20xx.altoke

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.sebag20xx.altoke.plataforma.PreferenciasAndroid
import cl.sebag20xx.altoke.plataforma.UbicadorAndroid
import androidx.lifecycle.lifecycleScope
import cl.sebag20xx.altoke.widget.AltokeWidget
import kotlinx.coroutines.launch
import cl.sebag20xx.altoke.ui.MetroApp
import cl.sebag20xx.altoke.ui.MetroTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels {
        viewModelFactory { initializer { MainViewModel(PreferenciasAndroid(applicationContext), UbicadorAndroid(applicationContext)) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MetroTheme { MetroApp(vm) } }
    }

    override fun onStart() {
        super.onStart()
        vm.iniciar()
    }

    override fun onStop() {
        vm.detener()
        // Al salir de la app el widget queda con los trenes recién vistos (y con la estación elegida).
        lifecycleScope.launch { AltokeWidget.actualizar(applicationContext) }
        super.onStop()
    }
}
