package com.example.model

import com.squareup.moshi.JsonClass

enum class AspectRatioMode(
    val widthPx: Int,
    val heightPx: Int,
    val label: String,
    val shortLabel: String
) {
    HORIZONTAL_16_9(1920, 1080, "16:9 YouTube HD", "16:9"),
    VERTICAL_9_16(1080, 1920, "9:16 Reels / Shorts", "9:16"),
    PORTRAIT_4_5(1080, 1350, "4:5 Instagram Feed", "4:5"),
    SQUARE_1_1(1080, 1080, "1:1 Square", "1:1"),
    CLASSIC_4_3(1440, 1080, "4:3 Classic", "4:3")
}

enum class ProjectCategory(val label: String, val defaultAspect: AspectRatioMode, val defaultSceneId: String) {
    CARTOON_STORY("Cartoon Story", AspectRatioMode.HORIZONTAL_16_9, "royal_darbar"),
    REELS_SHORTS("Reels & Shorts", AspectRatioMode.VERTICAL_9_16, "village_dawn"),
    MORAL_KAHANI("Moral Kahani", AspectRatioMode.HORIZONTAL_16_9, "mustard_farm"),
    YOUTUBE_EXPLAINER("YouTube Video", AspectRatioMode.HORIZONTAL_16_9, "newsroom_studio"),
    GREEN_SCREEN("Green Screen", AspectRatioMode.VERTICAL_9_16, "village_dawn")
}

enum class ExportResolutionPreset(val label: String, val shortEdgePx: Int) {
    SD_480P("480p Fast", 480),
    HD_720P("720p HD", 720),
    FHD_1080P("1080p Full HD", 1080)
}

enum class VoiceChangerPreset(
    val label: String,
    val pitchFactor: Float,
    val description: String
) {
    NORMAL("Normal", 1.0f, "Original voice"),
    CHILD("Baccha", 1.38f, "Cute kid voice"),
    FEMALE("Ladki / Ladies", 1.22f, "Bright female tone"),
    MALE("Male", 0.82f, "Deep male tone"),
    ELDERLY("Budha", 0.88f, "Elderly shaky tone"),
    DEMON("Rakshas", 0.68f, "Deep monster growl"),
    ROBOT("Robot", 1.0f, "Metallic robot"),
    CARTOON("Cartoon", 1.56f, "Playful high pitch")
}

enum class StageBgPreset(val label: String, val colorHex: Long) {
    LIGHT_GREY("Light Grey", 0xFFE6E6E6),
    DARK_VOID("Dark Slate", 0xFF141622),
    PURE_WHITE("White", 0xFFFFFFFF),
    CHROMA_GREEN("Chroma Green", 0xFF00FF00),
    VECTOR_SCENE("Vector Scene", 0xFF1B3B6F)
}

enum class BackgroundMode {
    SOLID_PRESET,
    VECTOR_SCENE,
    CHROMA_GREEN,
    IMAGE_FILE
}

enum class CharacterCategory(val displayName: String) {
    INDIAN_KISAN_RURAL("Indian Kisan & Rural"),
    INDIAN_MEN_WOMEN("Indian Men & Women"),
    KING_QUEEN_MYTHOLOGY("King, Queen & Mythology"),
    BHOOT_RAKSHAS_FANTASY("Bhoot, Rakshas & Fantasy"),
    SPIRITUAL_AYURVEDA("Spiritual & Ayurveda"),
    MODERN_PROFESSIONS("Modern Professions")
}

enum class CharacterPose(val label: String) {
    STANDING("Idle"),
    WALK("Walk"),
    RUN("Run"),
    SEATED_PADMASANA("Sit"),
    JUMP("Jump"),
    FALL("Fall Down"),
    PUNCH("Punch"),
    KICK("Kick"),
    DANCE("Dance"),
    WAVE("Wave"),
    POINT("Point"),
    LAUGH("Laugh"),
    CRY("Cry"),
    ANGRY_POSE("Angry"),
    THINKING("Thinking"),
    SCARED("Scared"),
    DRIVING_PUSHING("Drive/Push"),
    TALK("Talk"),
    SLEEP("Sleep")
}

enum class ChromaHandPose(val label: String) {
    NEUTRAL("Normal"),
    POINT("Point"),
    OPEN_PALM("Open Palm"),
    SWORD("Sword"),
    CUP("Cup / Tea"),
    RAISED("Raised")
}

enum class CharacterEmotion(val label: String) {
    NORMAL("Normal"),
    HAPPY("Happy"),
    ANGRY("Angry"),
    SAD("Sad"),
    SURPRISED("Surprised")
}

enum class HeadwearStyle {
    NONE,
    FARMER_PAGDI,
    MARATHA_PHETA,
    SARPANCH_TURBAN,
    SIKH_TURBAN,
    RAJASTHANI_SAFA,
    ROYAL_CROWN_MUKUT,
    QUEEN_TIARA,
    WARRIOR_HELMET,
    RAKSHAS_HORNS,
    BRAID_BUN_FLOWERS,
    PALLU_HEAD_COVER,
    SUFI_CAP,
    POLICE_PEAK_CAP,
    ARMY_BERET,
    CHEF_TOQUE,
    ASTRONAUT_HELMET,
    SCIENTIST_VISOR,
    MONK_SHAVED,
    WITCH_DISHEVELED,
    GHOST_DRAPE,
    ROBOT_ANTENNA,
    CRICKET_HELMET,
    HARD_HAT
}

enum class OutfitStyle {
    DHOTI_GAMCHA,
    SAREE_DRAPE,
    KURTA_PAJAMA,
    SHERWANI_DULHA,
    LEHENGA_DULHAN,
    ROYAL_ARMOR_CAPE,
    QUEEN_LEHENGA,
    RAKSHAS_ARMOR,
    GHOST_SHROUD,
    SKELETON_BONES,
    SAFFRON_ROBE,
    MONK_ROBE,
    DOCTOR_COAT,
    NURSE_SCRUBS,
    POLICE_KHAKI,
    ARMY_CAMO,
    JUDGE_GOWN,
    CORPORATE_SUIT,
    CHEF_APRON,
    SPACESUIT,
    CRICKET_JERSEY,
    ROBOT_CHASSIS,
    CASUAL_HOODIE,
    ENGINEER_VEST
}

enum class FacialHairStyle {
    NONE,
    HANDLEBAR_MUSTACHE,
    VILLAGE_MUSTACHE,
    ROYAL_MUSTACHE,
    FULL_BEARD,
    RISHI_LONG_BEARD,
    GOATEE,
    FANGS_TUSKS
}

enum class CharacterPropType {
    NONE,
    SICKLE_PLOUGH,
    EARTHEN_POT,
    FLUTE_BANSURI,
    ROYAL_SWORD,
    SPEAR_TRISHUL,
    BOW_ARROW,
    MACE_GADA,
    PALM_LEAF_SCROLL,
    KAMANDAL_BEADS,
    AYURVEDA_MORTAR,
    STETHOSCOPE,
    CHALK_BOOK,
    ROCKET_MODEL,
    BATON_WALKIE,
    GAVEL_LAWBOOK,
    LAPTOP_TABLET,
    MICROPHONE_MIC,
    FRYING_PAN,
    CRICKET_BAT,
    WRENCH_BLUEPRINT,
    LANTERN_SKULL
}

enum class GenderSilhouette {
    MASCULINE,
    FEMININE,
    MUSCULAR_GIANT,
    SLENDER_MYSTIC,
    ROBOTIC,
    SPECTRAL
}

data class CharacterTemplate(
    val id: String,
    val name: String,
    val category: CharacterCategory,
    val skinColorHex: Long,
    val hairColorHex: Long,
    val outfitPrimaryHex: Long,
    val outfitSecondaryHex: Long,
    val accentColorHex: Long,
    val headwear: HeadwearStyle,
    val outfit: OutfitStyle,
    val facialHair: FacialHairStyle,
    val prop: CharacterPropType,
    val silhouette: GenderSilhouette,
    val hasBindi: Boolean = false,
    val hasGlasses: Boolean = false,
    val hasTilak: Boolean = false
)

enum class LayerAnimationType(val label: String) {
    NONE("None"),
    FADE("Fade In"),
    POP("Pop Zoom"),
    SLIDE_LEFT("Slide L"),
    SLIDE_RIGHT("Slide R"),
    BOUNCE("Bounce"),
    FLOAT("Float")
}

enum class EasingCurve(val label: String) {
    LINEAR("Linear"),
    EASE_IN("Ease In"),
    EASE_OUT("Ease Out"),
    EASE_IN_OUT("Smooth")
}

enum class SceneTransitionType(val label: String) {
    NONE("None"),
    FADE("Fade"),
    CROSS_DISSOLVE("Dissolve"),
    SLIDE("Slide L"),
    SLIDE_RIGHT("Slide R"),
    SLIDE_UP("Slide Up"),
    SLIDE_DOWN("Slide Down"),
    ZOOM("Zoom In"),
    ZOOM_OUT("Zoom Out"),
    WIPE("Wipe"),
    CIRCLE_IRIS("Iris"),
    FLASH_WHITE("Flash"),
    SPIN_ZOOM("Spin")
}

enum class CameraShakePreset(val label: String) {
    NONE("Off"),
    SUBTLE_HANDHELD("Handheld"),
    ACTION_IMPACT("Impact"),
    EARTHQUAKE("Quake")
}

enum class BoneAttachmentTarget(val label: String) {
    NONE("Free"),
    LEFT_HAND("L Hand"),
    RIGHT_HAND("R Hand"),
    HEAD("Head"),
    TORSO("Torso"),
    VEHICLE_SEAT("Ride/Push")
}

enum class TextBubbleStyle(val label: String) {
    NONE("Plain"),
    SPEECH_BUBBLE("Speech"),
    THOUGHT_BUBBLE("Thought"),
    SHOUT_BURST("Shout")
}

enum class TextFontFamily(val label: String) {
    DEFAULT("Sans Bold"),
    SERIF("Serif"),
    MONOSPACE("Mono"),
    CASUAL("Display"),
    CURSIVE_BOLD("Classic")
}

enum class MouthViseme(val label: String) {
    CLOSED("Closed"),
    NEUTRAL("Neutral"),
    SMALL_OPEN("Small"),
    WIDE_OPEN("Open Ah"),
    O_ROUND("Round O"),
    E_SMILE("Smile Ee"),
    FV_TEETH("Teeth F/V")
}

enum class PngRigMode(val label: String) {
    AUTO_CHROMA_SHEET("Chroma Sheet"),
    SINGLE_PNG_FACE_RIG("Single / Cutout PNG")
}

@JsonClass(generateAdapter = true)
data class NormalizedFaceRect(
    val x: Float = 0.50f,
    val y: Float = 0.72f,
    val w: Float = 0.20f,
    val h: Float = 0.10f
)

@JsonClass(generateAdapter = true)
data class BoneIkOffsets(
    val headDx: Float = 0f,
    val headDy: Float = 0f,
    val torsoDx: Float = 0f,
    val torsoDy: Float = 0f,
    val leftElbowDx: Float = 0f,
    val leftElbowDy: Float = 0f,
    val leftHandDx: Float = 0f,
    val leftHandDy: Float = 0f,
    val rightElbowDx: Float = 0f,
    val rightElbowDy: Float = 0f,
    val rightHandDx: Float = 0f,
    val rightHandDy: Float = 0f,
    val leftKneeDx: Float = 0f,
    val leftKneeDy: Float = 0f,
    val leftFootDx: Float = 0f,
    val leftFootDy: Float = 0f,
    val rightKneeDx: Float = 0f,
    val rightKneeDy: Float = 0f,
    val rightFootDx: Float = 0f,
    val rightFootDy: Float = 0f
)

@JsonClass(generateAdapter = true)
data class ParentLinkConfig(
    val parentLayerId: String? = null,
    val targetBone: BoneAttachmentTarget = BoneAttachmentTarget.NONE,
    val offsetXNorm: Float = 0f,
    val offsetYNorm: Float = 0f,
    val rotationOffsetDeg: Float = 0f,
    val scaleMul: Float = 1.0f,
    val syncPose: CharacterPose? = null
)

@JsonClass(generateAdapter = true)
data class ChromaKeyConfig(
    val enabled: Boolean = false,
    val keyGreen: Boolean = true,
    val threshold: Float = 0.28f,
    val smoothness: Float = 0.14f
)

@JsonClass(generateAdapter = true)
data class ColorGradingConfig(
    val brightness: Float = 0f,
    val contrast: Float = 1.0f,
    val saturation: Float = 1.0f
)

@JsonClass(generateAdapter = true)
data class ActivityKeyframe(
    val timeSec: Float,
    val x: Float,
    val y: Float,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val flippedHorizontal: Boolean = false,
    val flippedVertical: Boolean = false,
    val pose: CharacterPose = CharacterPose.STANDING,
    val emotion: CharacterEmotion = CharacterEmotion.NORMAL,
    val handPose: ChromaHandPose = ChromaHandPose.NEUTRAL,
    val isSpeaking: Boolean = false,
    val viseme: MouthViseme = MouthViseme.NEUTRAL,
    val speakEnergy: Float = 0f,
    val eyeBlink: Float = 0f,
    val eyeGazeX: Float = 0f,
    val eyeGazeY: Float = 0f,
    val eyebrowRaise: Float = 0f,
    val eyebrowTiltDeg: Float = 0f,
    val headTiltDeg: Float = 0f,
    val easing: EasingCurve = EasingCurve.LINEAR,
    val ikOffsets: BoneIkOffsets = BoneIkOffsets(),
    val parentAttached: Boolean = true
)

@JsonClass(generateAdapter = true)
data class CharacterLayer(
    val id: String,
    val templateId: String,
    val name: String,
    val startTimeSec: Float = 0f,
    val endTimeSec: Float = 15f,
    val startX: Float = 0.5f,
    val startY: Float = 0.62f,
    val endX: Float = 0.5f,
    val endY: Float = 0.62f,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val speed: Float = 1.0f,
    val animation: LayerAnimationType = LayerAnimationType.NONE,
    val flippedHorizontal: Boolean = false,
    val flippedVertical: Boolean = false,
    val zOrder: Int = 1,
    val pose: CharacterPose = CharacterPose.STANDING,
    val emotion: CharacterEmotion = CharacterEmotion.NORMAL,
    val isSpeaking: Boolean = true,
    val smoothMotion: Boolean = true,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val opacity: Float = 1.0f,
    val eyeBlink: Float = 0f,
    val eyeGazeX: Float = 0f,
    val eyeGazeY: Float = 0f,
    val eyebrowRaise: Float = 0f,
    val eyebrowTiltDeg: Float = 0f,
    val headTiltDeg: Float = 0f,
    val mouthOffsetX: Float = 0f,
    val mouthOffsetY: Float = 0f,
    val mouthWidthScale: Float = 1.0f,
    val mouthHeightScale: Float = 1.0f,
    val autoBlinkEnabled: Boolean = true,
    val linkedVoiceTrackId: String? = null,
    val voiceLanguageTag: String = "hi-IN",
    val inTransition: SceneTransitionType = SceneTransitionType.NONE,
    val outTransition: SceneTransitionType = SceneTransitionType.NONE,
    val transitionDurationSec: Float = 0.5f,
    val ikOffsets: BoneIkOffsets = BoneIkOffsets(),
    val parentLink: ParentLinkConfig = ParentLinkConfig(),
    val activityKeyframes: List<ActivityKeyframe> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SpriteCharacterLayer(
    val id: String,
    val name: String,
    val spriteSheetPath: String, // "bundled:sample_queen" or absolute local file path
    val startTimeSec: Float = 0f,
    val endTimeSec: Float = 15f,
    val startX: Float = 0.5f,
    val startY: Float = 0.62f,
    val endX: Float = 0.5f,
    val endY: Float = 0.62f,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val speed: Float = 1.0f,
    val animation: LayerAnimationType = LayerAnimationType.NONE,
    val flippedHorizontal: Boolean = false,
    val flippedVertical: Boolean = false,
    val zOrder: Int = 3,
    val pose: CharacterPose = CharacterPose.STANDING,
    val handPose: ChromaHandPose = ChromaHandPose.NEUTRAL,
    val isSpeaking: Boolean = true,
    val smoothMotion: Boolean = true,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val opacity: Float = 1.0f,
    val headOffsetX: Float = 0f,
    val headOffsetY: Float = 0f,
    val armOffsetX: Float = 0f,
    val armOffsetY: Float = 0f,
    val legOffsetY: Float = 0f,
    val rigProportionScale: Float = 1.0f,
    val rigMode: PngRigMode = PngRigMode.AUTO_CHROMA_SHEET,
    // Head-local normalized coordinates [0..1] within the head bounding box
    val mouthBox: NormalizedFaceRect = NormalizedFaceRect(0.50f, 0.72f, 0.20f, 0.10f),
    val eyesBox: NormalizedFaceRect = NormalizedFaceRect(0.50f, 0.42f, 0.36f, 0.14f),
    val eyebrowsBox: NormalizedFaceRect = NormalizedFaceRect(0.50f, 0.28f, 0.38f, 0.10f),
    val headBoxInImage: NormalizedFaceRect = NormalizedFaceRect(0.50f, 0.24f, 0.38f, 0.28f),
    val mouthOffsetX: Float = 0f,
    val mouthOffsetY: Float = 0f,
    val mouthWidthScale: Float = 1.0f,
    val mouthHeightScale: Float = 1.0f,
    val customVisemePaths: Map<String, String> = emptyMap(),
    val mouthColorHex: Long = 0xFFB83B4A,
    val useCustomFacialOverlay: Boolean = false,
    val emotion: CharacterEmotion = CharacterEmotion.NORMAL,
    val eyeBlink: Float = 0f,
    val eyeGazeX: Float = 0f,
    val eyeGazeY: Float = 0f,
    val eyebrowRaise: Float = 0f,
    val eyebrowTiltDeg: Float = 0f,
    val headTiltDeg: Float = 0f,
    val autoBlinkEnabled: Boolean = true,
    val linkedVoiceTrackId: String? = null,
    val voiceLanguageTag: String = "hi-IN",
    val inTransition: SceneTransitionType = SceneTransitionType.NONE,
    val outTransition: SceneTransitionType = SceneTransitionType.NONE,
    val transitionDurationSec: Float = 0.5f,
    val ikOffsets: BoneIkOffsets = BoneIkOffsets(),
    val parentLink: ParentLinkConfig = ParentLinkConfig(),
    val activityKeyframes: List<ActivityKeyframe> = emptyList()
)

enum class VectorShapeKind(val label: String) {
    CIRCLE("Circle"),
    ROUNDED_RECT("Rounded Rectangle"),
    STAR("Star"),
    MULTIFOIL("Multifoil"),
    ARC("Arc"),
    TRIANGLE("Triangle"),
    HEXAGON("Hexagon"),
    ARROW("Arrow")
}

@JsonClass(generateAdapter = true)
data class ShapeLayer(
    val id: String,
    val name: String,
    val kind: VectorShapeKind,
    val startTimeSec: Float = 0f,
    val endTimeSec: Float = 15f,
    val startX: Float = 0.5f,
    val startY: Float = 0.5f,
    val endX: Float = 0.5f,
    val endY: Float = 0.5f,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val animation: LayerAnimationType = LayerAnimationType.NONE,
    val flippedHorizontal: Boolean = false,
    val flippedVertical: Boolean = false,
    val smoothMotion: Boolean = true,
    val fillColorHex: Long = 0xFF3E63B8,
    val borderColorHex: Long = 0xFFFFFFFF,
    val borderWidthDp: Float = 0f,
    val opacity: Float = 1.0f,
    val zOrder: Int = 1,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val inTransition: SceneTransitionType = SceneTransitionType.NONE,
    val outTransition: SceneTransitionType = SceneTransitionType.NONE,
    val transitionDurationSec: Float = 0.5f,
    val activityKeyframes: List<ActivityKeyframe> = emptyList()
)

enum class PropSourceType {
    BUILT_IN_VECTOR_EMOJI,
    LOCAL_IMAGE_FILE
}

@JsonClass(generateAdapter = true)
data class PropLayer(
    val id: String,
    val name: String,
    val sourceType: PropSourceType,
    val glyphOrPath: String,
    val startTimeSec: Float = 0f,
    val endTimeSec: Float = 15f,
    val startX: Float = 0.5f,
    val startY: Float = 0.45f,
    val endX: Float = 0.5f,
    val endY: Float = 0.45f,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val animation: LayerAnimationType = LayerAnimationType.NONE,
    val flippedHorizontal: Boolean = false,
    val flippedVertical: Boolean = false,
    val smoothMotion: Boolean = true,
    val zOrder: Int = 2,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val opacity: Float = 1.0f,
    val inTransition: SceneTransitionType = SceneTransitionType.NONE,
    val outTransition: SceneTransitionType = SceneTransitionType.NONE,
    val transitionDurationSec: Float = 0.5f,
    val parentLink: ParentLinkConfig = ParentLinkConfig(),
    val activityKeyframes: List<ActivityKeyframe> = emptyList()
)

@JsonClass(generateAdapter = true)
data class VideoLayer(
    val id: String,
    val name: String,
    val filePath: String,
    val sourceDurationSec: Float = 10f,
    val startTimeSec: Float = 0f,
    val endTimeSec: Float = 10f,
    val trimStartSec: Float = 0f,
    val trimEndSec: Float = 10f,
    val startX: Float = 0.5f,
    val startY: Float = 0.5f,
    val endX: Float = 0.5f,
    val endY: Float = 0.5f,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1.0f,
    val volume: Float = 1.0f,
    val speed: Float = 1.0f,
    val isReversed: Boolean = false,
    val isMuted: Boolean = false,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val animation: LayerAnimationType = LayerAnimationType.NONE,
    val flippedHorizontal: Boolean = false,
    val flippedVertical: Boolean = false,
    val smoothMotion: Boolean = true,
    val zOrder: Int = 1,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val inTransition: SceneTransitionType = SceneTransitionType.NONE,
    val outTransition: SceneTransitionType = SceneTransitionType.NONE,
    val transitionDurationSec: Float = 0.5f,
    val activityKeyframes: List<ActivityKeyframe> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SceneKeyframe(
    val id: String,
    val timestampSec: Float = 0f,
    val durationSec: Float = 15f,
    val backgroundMode: BackgroundMode = BackgroundMode.VECTOR_SCENE,
    val vectorSceneId: String = "village_dawn",
    val solidColorHex: Long = 0xFFE6E6E6,
    val imagePath: String? = null,
    val label: String = "Scene 1",
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val transition: SceneTransitionType = SceneTransitionType.NONE,
    val transitionDurationSec: Float = 0.6f,
    val parallaxFactor: Float = 0.25f
)

enum class TextTrackType(val label: String) {
    HEADLINE_BANNER("Top Headline Banner"),
    CENTER_CAPTION("Center Caption"),
    DIALOGUE_SUBTITLE("Dialogue Subtitle"),
    BOTTOM_WATERMARK("Bottom Watermark")
}

@JsonClass(generateAdapter = true)
data class TextOverlayItem(
    val id: String,
    val trackType: TextTrackType,
    val text: String,
    val startTimeSec: Float = 0f,
    val endTimeSec: Float = 15f,
    val textColorHex: Long = 0xFFFFFFFF,
    val bgColorHex: Long = 0xCC11131A,
    val fontSizeSp: Float = 20f,
    val fontFamily: TextFontFamily = TextFontFamily.DEFAULT,
    val posX: Float? = null,
    val posY: Float? = null,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1.0f,
    val hasBackground: Boolean = true,
    val animation: LayerAnimationType = LayerAnimationType.NONE,
    val bubbleStyle: TextBubbleStyle = TextBubbleStyle.NONE,
    val typewriterReveal: Boolean = false,
    val attachedCharacterId: String? = null,
    val attachOffsetX: Float = 0f,
    val attachOffsetY: Float = -0.22f,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val isAutoCaption: Boolean = false,
    val inTransition: SceneTransitionType = SceneTransitionType.NONE,
    val outTransition: SceneTransitionType = SceneTransitionType.NONE,
    val transitionDurationSec: Float = 0.5f
)

enum class AudioSourceType(val label: String) {
    TTS_OFFLINE("Offline Device TTS"),
    VOICE_RECORDING("Mic Voice Recording"),
    VOICEOVER_FILE("Local Voiceover File"),
    LOCAL_BGM("Local Audio BGM"),
    SFX_CLIP("Sound Effect")
}

@JsonClass(generateAdapter = true)
data class AudioTrackItem(
    val id: String,
    val title: String,
    val sourceType: AudioSourceType,
    val filePath: String,
    val rawFilePath: String? = null,
    val voicePreset: VoiceChangerPreset = VoiceChangerPreset.NORMAL,
    val startTimeSec: Float = 0f,
    val durationSec: Float = 10f,
    val trimStartSec: Float = 0f,
    val fadeInSec: Float = 0f,
    val fadeOutSec: Float = 0f,
    val speed: Float = 1.0f,
    val isMuted: Boolean = false,
    val syncedCharacterId: String? = null,
    val volume: Float = 1.0f,
    val isBgm: Boolean = false,
    val autoDuckingEnabled: Boolean = true,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val waveformPeaks: List<Float> = emptyList()
)

enum class TtsEngineMode(val label: String) {
    DEVICE_OFFLINE("Offline Speech (Hindi / English)")
}

enum class ExportFormat(
    val title: String,
    val extension: String,
    val mimeType: String,
    val description: String
) {
    MP4_H264_AAC(
        "MP4 Video (H.264 + AAC)",
        "mp4",
        "video/mp4",
        "1080p hardware-encoded video with mixed audio"
    ),
    WEBM_VP8(
        "WebM Video (VP8)",
        "webm",
        "video/webm",
        "Lightweight VP8 vector animation video"
    ),
    PNG_SEQUENCE_ZIP(
        "PNG Frame Sequence (.zip)",
        "zip",
        "application/zip",
        "Lossless individual 1080p PNG frames"
    ),
    PNG_SINGLE_FRAME(
        "Frame Snapshot (.png)",
        "png",
        "image/png",
        "Current playhead frame as 1080p PNG"
    ),
    AUDIO_M4A_AAC(
        "Mixed Audio (.m4a)",
        "m4a",
        "audio/mp4",
        "Mixed Voiceover + BGM in AAC format"
    ),
    AUDIO_WAV_PCM(
        "Lossless Audio (.wav)",
        "wav",
        "audio/wav",
        "Uncompressed 44.1kHz PCM audio mix"
    )
}

enum class TimelineSnapMode(val label: String) {
    FREE("FREE"),
    SNAP("SNAP"),
    AUTO_ARRANGE("AUTO")
}

enum class TimelineLayerType(val label: String) {
    BACKGROUND("Background"),
    VIDEO("Video"),
    AUDIO("Audio"),
    TEXT("Text"),
    CHROMA_CHARACTER("Chroma"),
    CHARACTER("Character"),
    IMAGE_PROP("Image"),
    SHAPE("Shape")
}

@JsonClass(generateAdapter = true)
data class StudioProject(
    val id: String,
    val title: String,
    val category: ProjectCategory = ProjectCategory.CARTOON_STORY,
    val aspectRatio: AspectRatioMode = AspectRatioMode.VERTICAL_9_16,
    val fps: Int = 30,
    val bgPreset: StageBgPreset = StageBgPreset.VECTOR_SCENE,
    val durationSec: Float = 15f,
    val cameraZoom: Float = 1.0f,
    val cameraPanX: Float = 0f,
    val cameraPanY: Float = 0f,
    val chromaKeyEnabled: Boolean = false,
    val chromaKeyConfig: ChromaKeyConfig = ChromaKeyConfig(),
    val colorGrading: ColorGradingConfig = ColorGradingConfig(),
    val onionSkinEnabled: Boolean = false,
    val cameraShakePreset: CameraShakePreset = CameraShakePreset.NONE,
    val spriteCharacters: List<SpriteCharacterLayer> = emptyList(),
    val characters: List<CharacterLayer> = emptyList(),
    val shapes: List<ShapeLayer> = emptyList(),
    val props: List<PropLayer> = emptyList(),
    val videos: List<VideoLayer> = emptyList(),
    val sceneKeyframes: List<SceneKeyframe> = emptyList(),
    val textOverlays: List<TextOverlayItem> = emptyList(),
    val audioTracks: List<AudioTrackItem> = emptyList(),
    val scriptText: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class BuiltInVectorScene(
    val id: String,
    val name: String,
    val category: String,
    val skyTopHex: Long,
    val skyBottomHex: Long,
    val groundTopHex: Long,
    val groundBottomHex: Long,
    val accentHex: Long
)

data class BuiltInPropItem(
    val id: String,
    val name: String,
    val glyph: String,
    val category: String
)
