package br.com.korczaktech.auroraeds
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import br.com.korczaktech.auroraeds.ui.AuroraApp
import br.com.korczaktech.auroraeds.ui.theme.AuroraTheme
class MainActivity:ComponentActivity(){override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{AuroraTheme{AuroraApp()}}}}
