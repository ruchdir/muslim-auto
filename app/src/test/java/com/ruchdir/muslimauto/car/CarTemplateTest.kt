package com.ruchdir.muslimauto.car

import androidx.car.app.model.Action
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CarTemplateTest {

    @Test
    fun surfaceThatPansOffersThePanButtonOnTheMap() {
        val template = DashBridgeMainScreen.navigationTemplate()
        assertEquals(listOf(Action.TYPE_PAN), template.mapActionStrip!!.actions.map { it.type })
        assertEquals(1, template.actionStrip!!.actions.size)
    }
}
