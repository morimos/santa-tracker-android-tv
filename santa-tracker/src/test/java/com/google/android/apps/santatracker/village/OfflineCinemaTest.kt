/* Copyright 2026 Weihnachtsdorf TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.*
import org.junit.Test

class OfflineCinemaTest {
    private val main = File("src/main")

    @Test fun cinemaIsPrivateWithoutNetworkOrBroadPhotoAccess() {
        val manifest = DocumentBuilderFactory.newInstance()
            .newDocumentBuilder().parse(main.resolve("AndroidManifest.xml"))
        val elements = manifest.getElementsByTagName("*")
        var shows = 0
        for (index in 0 until elements.length) {
            val item = elements.item(index)
            val name = item.attributes.getNamedItem("android:name")?.nodeValue ?: continue
            if (item.nodeName.startsWith("uses-permission")) {
                assertFalse(name, name in setOf("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE",
                    "android.permission.READ_MEDIA_IMAGES", "android.permission.READ_EXTERNAL_STORAGE"))
            }
            if (item.nodeName == "activity" && name.endsWith(".PictureShowActivity")) {
                assertEquals("false", item.attributes.getNamedItem("android:exported").nodeValue)
                shows++
            }
            if (item.nodeName == "activity") assertFalse(name, name.endsWith(".CinemaActivity"))
        }
        assertEquals(1, shows)
        assertEquals(films, CinemaProgram.values().map { it.card })
    }

    @Test fun eachPosterIsLocalAndNavigationPreservesTheSelectedColumn() {
        assertEquals(listOf(Stop.LIGHT, Stop.LOG, Stop.PENGUIN), films)
        for ((column, poster) in films.withIndex()) {
            val image = main.resolve("assets/dorf/" + poster.asset + ".png")
            assertTrue(image.name, image.isFile && image.length() > 0)
            val model = VillageModel()
            model.select(poster)
            assertEquals(column, model.column)
            assertEquals(villageSections.first().cardForColumn(column), model.back())
            model.select(model.move(Way.DOWN))
            assertEquals(poster, model.back())
        }
    }
}
