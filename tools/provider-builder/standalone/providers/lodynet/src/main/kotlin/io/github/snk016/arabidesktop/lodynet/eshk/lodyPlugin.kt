package io.github.snk016.arabidesktop.lodynet.eshk
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin
import android.content.Context
import io.github.snk016.arabidesktop.lodynet.lagradost.cloudstream3.plugins.LodyNet

@CloudstreamPlugin
class eishkPlugin: Plugin() {
    override fun load(context: Context) {
        registerMainAPI(LodyNet())
    }
}