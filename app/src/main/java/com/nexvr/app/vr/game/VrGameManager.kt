package com.nexvr.app.vr.game

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class VrPlatformSection(val label: String) {
    GAME_LIBRARY("Home / Games"),
    VR_SETTINGS("VR Settings"),
    HAND_CALIBRATION("Hand Calibration"),
    ABOUT_DEVELOPER("About / Developer")
}

enum class VrGameId(
    val title: String,
    val shortDescription: String,
    val controlsHint: String
) {
    FRUIT_KATANA(
        title = "VR Fruit Katana",
        shortDescription = "Slice 3D flying fruits with real hand katana swings & build fiery combos.",
        controlsHint = "Swipe tracked hand rapidly (or Gaze + Volume/Tap slash)"
    ),
    ZOMBIE_DEFENSE(
        title = "VR Zombie Defense",
        shortDescription = "Defend the neon corridor against cartoon zombie waves with your blaster.",
        controlsHint = "Point index finger to aim, Pinch (or Volume/Tap) to fire"
    ),
    VR_FOOTBALL(
        title = "VR Football",
        shortDescription = "Aim around an agile 3D goalkeeper & curl penalty strikes into the net.",
        controlsHint = "Aim corner with hand/gaze & Pinch-release or flick up to shoot"
    ),
    VR_CRICKET(
        title = "VR Cricket",
        shortDescription = "Time real hand bat swings against fast, spin & bouncer deliveries.",
        controlsHint = "Swipe hand across pitch at impact (or Volume/Tap timed swing)"
    )
}

enum class VrDifficulty(val label: String, val speedMultiplier: Float) {
    EASY("Easy", 0.82f),
    MEDIUM("Medium", 1.0f),
    HARD("Hard", 1.32f)
}

data class VrPlatformState(
    val activeSection: VrPlatformSection = VrPlatformSection.GAME_LIBRARY,
    val activeGame: VrGameId? = null,
    val loadingGame: VrGameId? = null,
    val difficultyByGame: Map<VrGameId, VrDifficulty> = mapOf(
        VrGameId.FRUIT_KATANA to VrDifficulty.MEDIUM,
        VrGameId.ZOMBIE_DEFENSE to VrDifficulty.MEDIUM,
        VrGameId.VR_FOOTBALL to VrDifficulty.MEDIUM,
        VrGameId.VR_CRICKET to VrDifficulty.MEDIUM
    )
)

class VrGameManager {

    private val _state = MutableStateFlow(VrPlatformState())
    val state: StateFlow<VrPlatformState> = _state.asStateFlow()

    private var lastNavMs = 0L

    fun selectSection(section: VrPlatformSection) {
        val now = System.currentTimeMillis()
        if (now - lastNavMs < 180L) return
        lastNavMs = now
        _state.update { it.copy(activeSection = section, activeGame = null, loadingGame = null) }
    }

    fun startLoadingGame(gameId: VrGameId) {
        val now = System.currentTimeMillis()
        if (now - lastNavMs < 220L) return
        lastNavMs = now
        _state.update { it.copy(loadingGame = gameId) }
    }

    fun finishLoadingAndEnterGame(gameId: VrGameId) {
        _state.update {
            if (it.loadingGame == gameId) {
                it.copy(activeGame = gameId, loadingGame = null)
            } else {
                it
            }
        }
    }

    fun exitCurrentGame() {
        _state.update { it.copy(activeGame = null, loadingGame = null, activeSection = VrPlatformSection.GAME_LIBRARY) }
    }

    fun setDifficulty(gameId: VrGameId, difficulty: VrDifficulty) {
        _state.update {
            it.copy(difficultyByGame = it.difficultyByGame + (gameId to difficulty))
        }
    }

    fun handleSystemBack(): Boolean {
        val cur = _state.value
        if (cur.loadingGame != null) {
            _state.update { it.copy(loadingGame = null) }
            return true
        }
        if (cur.activeGame != null) {
            exitCurrentGame()
            return true
        }
        if (cur.activeSection != VrPlatformSection.GAME_LIBRARY) {
            selectSection(VrPlatformSection.GAME_LIBRARY)
            return true
        }
        return false
    }
}
