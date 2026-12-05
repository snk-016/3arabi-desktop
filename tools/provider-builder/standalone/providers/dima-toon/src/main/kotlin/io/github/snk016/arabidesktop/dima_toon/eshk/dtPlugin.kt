package io.github.snk016.arabidesktop.dima_toon.eshk
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin
import android.content.Context
import io.github.snk016.arabidesktop.dima_toon.dima.DimaToonProvider

@CloudstreamPlugin
class eishkPlugin: Plugin() {
    override fun load(context: Context) {
        registerMainAPI(DimaToonProvider())
    }
}