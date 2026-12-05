package io.github.snk016.arabidesktop.carateen

import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin

@CloudstreamPlugin
class CarateenPlugin : Plugin() {
    override fun load() {
        registerMainAPI(CarateenProvider())
    }
}
