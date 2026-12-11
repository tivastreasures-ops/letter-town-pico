package com.lettertown.pico

import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.Stage

/** Letter Town on PICO: the story board window, and the garden table in 3D around the player. */
fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        DefaultWindowContainer {
            PicoTheme { StoryBoard() }
        }
        Stage(GARDEN_STAGE_ID) { GardenStage() }
    }
