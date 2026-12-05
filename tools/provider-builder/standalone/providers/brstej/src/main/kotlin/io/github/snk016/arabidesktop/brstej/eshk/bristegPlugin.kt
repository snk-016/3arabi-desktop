package io.github.snk016.arabidesktop.brstej.eshk
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin
import android.content.Context
import io.github.snk016.arabidesktop.brstej.bristeg.BrstejProvider

@CloudstreamPlugin
class eishkPlugin: Plugin() {
    override fun load(context: Context) {
        registerMainAPI(BrstejProvider())
    }
}