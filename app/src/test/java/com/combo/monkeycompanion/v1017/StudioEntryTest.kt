package com.combo.monkeycompanion.v1017

import android.content.Intent
import com.combo.monkeycompanion.character.CustomCompanionRegistry
import com.combo.monkeycompanion.character.CustomCompanionStore
import com.combo.monkeycompanion.ui.CompanionStudioActivity
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StudioEntryTest {
    @Test fun leavingCreateYourOwnDoesNotSaveAnUnfinishedCharacter() {
        val context = RuntimeEnvironment.getApplication()
        val before = CustomCompanionStore.activeSpec(context)
        val known = CustomCompanionRegistry.allSpecs()
        val wasSaved = CustomCompanionStore.isSaved(context, before.id)

        val create = Intent(context, CompanionStudioActivity::class.java)
            .putExtra(CompanionStudioActivity.EXTRA_CREATE, true)
        // Exercise draft persistence through pause without attaching the continuously animated stage.
        Robolectric.buildActivity(CompanionStudioActivity::class.java, create)
            .create().start().resume().pause().stop().destroy()

        assertEquals(known, CustomCompanionRegistry.allSpecs())
        assertEquals(before, CustomCompanionStore.activeSpec(context))
        assertEquals(wasSaved, CustomCompanionStore.isSaved(context, before.id))
    }
}
