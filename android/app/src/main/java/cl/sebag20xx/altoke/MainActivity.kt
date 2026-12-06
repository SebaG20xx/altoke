package cl.sebag20xx.altoke

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import cl.sebag20xx.altoke.ui.MetroApp
import cl.sebag20xx.altoke.ui.MetroTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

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
        super.onStop()
    }
}
