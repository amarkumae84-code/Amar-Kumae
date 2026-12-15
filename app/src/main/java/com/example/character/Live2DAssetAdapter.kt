package com.example.character

/**
 * Extensible contract for replacing the built-in Jetpack Compose 2D Anime renderer
 * with an external Live2D Cubism SDK surface (e.g., GLSurfaceView + CubismModel).
 *
 * Integration steps when Live2D Cubism SDK for Android is added:
 * 1. Add the licensed Live2D Cubism SDK AAR/native libraries under app/libs/.
 * 2. Place your .model3.json, .moc3, physics3.json, and texture PNGs in app/src/main/assets/character/.
 * 3. Implement [Live2DRendererBridge] to map [CharacterState] -> MotionGroup and [mouthOpenness] -> ParamMouthOpenY.
 * 4. Swap [AnimeAssistantCanvas] in CharacterAvatarHost with your Live2D AndroidView renderer.
 */
data class Live2DModelManifest(
    val modelId: String,
    val displayName: String,
    val modelJsonAssetPath: String?,
    val isLive2DSdkBundled: Boolean
)

enum class Live2DMotionGroup {
    IDLE,
    TAP_BODY,
    LISTENING,
    THINKING,
    SPEAKING,
    HAPPY,
    ERROR,
    SLEEP
}

interface CharacterRendererAdapter {
    val manifest: Live2DModelManifest
    fun mapStateToMotion(state: CharacterState): Live2DMotionGroup
}

class BuiltInComposeAnimeAdapter : CharacterRendererAdapter {
    override val manifest: Live2DModelManifest = Live2DModelManifest(
        modelId = "jarvis_aria_2d_compose",
        displayName = "Aria-J (Compose 2D Animated Engine)",
        modelJsonAssetPath = null,
        isLive2DSdkBundled = false
    )

    override fun mapStateToMotion(state: CharacterState): Live2DMotionGroup = when (state) {
        CharacterState.IDLE -> Live2DMotionGroup.IDLE
        CharacterState.LISTENING -> Live2DMotionGroup.LISTENING
        CharacterState.THINKING -> Live2DMotionGroup.THINKING
        CharacterState.SPEAKING -> Live2DMotionGroup.SPEAKING
        CharacterState.HAPPY -> Live2DMotionGroup.HAPPY
        CharacterState.WAITING -> Live2DMotionGroup.IDLE
        CharacterState.ERROR -> Live2DMotionGroup.ERROR
        CharacterState.OFFLINE -> Live2DMotionGroup.SLEEP
    }
}
