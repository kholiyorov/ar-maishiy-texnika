package uz.ar.maishiytexnika

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import uz.ar.maishiytexnika.data.Catalog
import uz.ar.maishiytexnika.ui.ArScreen
import uz.ar.maishiytexnika.ui.AppTheme
import uz.ar.maishiytexnika.ui.CatalogScreen

/**
 * Ilovaning yagona oynasi. Ikki ekran o'rtasida almashadi:
 *  1) 3D-modellar katalogi;
 *  2) AR-kamera ekrani (tanlangan buyumni real xonaga joylashtirish).
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppTheme {
                val context = LocalContext.current
                val catalog = remember { Catalog.load(context) }
                // null — katalog ekrani, aks holda AR ekrani shu buyum bilan ochiladi
                var arApplianceId by rememberSaveable { mutableStateOf<String?>(null) }

                val startId = arApplianceId
                if (startId == null) {
                    CatalogScreen(
                        catalog = catalog,
                        onOpenAr = { arApplianceId = it.id },
                    )
                } else {
                    BackHandler { arApplianceId = null }
                    ArScreen(
                        catalog = catalog,
                        initialApplianceId = startId,
                        onBack = { arApplianceId = null },
                    )
                }
            }
        }
    }
}
