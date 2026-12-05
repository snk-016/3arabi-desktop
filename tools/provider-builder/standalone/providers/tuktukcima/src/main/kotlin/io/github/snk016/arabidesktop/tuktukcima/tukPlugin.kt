package io.github.snk016.arabidesktop.tuktukcima

import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin
import android.content.Context

@CloudstreamPlugin
class TukTukHdPlugin: Plugin() {
    override fun load(context: Context) {
        registerMainAPI(TukTukHd())
        registerExtractorAPI(VideolandExtractor())
    }
}