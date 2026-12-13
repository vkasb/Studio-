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
    ELDERLY("Budha", 0.88f, "Elderly shaky tone"),
    DEMON("Rakshas", 0.68f, "Deep monster growl"),
    ROBOT("Robot", 1.0f, "Metallic AI robot"),
    CARTOON("Cartoon", 1.56f, "Playful chipmunk")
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
    TALK("Talk"),
    ANGRY_POSE("Angry"),
    SEATED_PADMASANA("Sit"),
    KICK("Kick"),
    PUNCH("Punch"),
    DANCE("Dance"),
    FALL("Fall"),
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

enum class OnlineAssetCategory(val label: String, val defaultQuery: String) {
    ALL("All", "cartoon vector"),
    CHARACTERS("Characters", "cartoon character png"),
    VEHICLES("Vehicles", "cartoon car vector"),
    OBJECTS("Objects", "cartoon prop object"),
    BACKGROUNDS("BG Photos", "landscape background scene")
}

@JsonClass(generateAdapter = true)
data class NormalizedFaceRect(
    val x: Float = 0.50f,
    val y: Float = 0.34f,
    val w: Float = 0.22f,
    val h: Float = 0.12f
)

@JsonClass(generateAdapter = true)
data class ActivityKeyframe(
    val timeSec: Float,
    val x: Float,
    val y: Float,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val flippedHorizontal: Boolean = false,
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
    val headTiltDeg: Float = 0f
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
    val autoBlinkEnabled: Boolean = true,
    val linkedVoiceTrackId: String? = null,
    val voiceLanguageTag: String = "hi-IN",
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
    val mouthBox: NormalizedFaceRect = NormalizedFaceRect(0.50f, 0.34f, 0.22f, 0.12f),
    val eyesBox: NormalizedFaceRect = NormalizedFaceRect(0.50f, 0.23f, 0.30f, 0.10f),
    val eyebrowsBox: NormalizedFaceRect = NormalizedFaceRect(0.50f, 0.17f, 0.32f, 0.08f),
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
    val smoothMotion: Boolean = true,
    val fillColorHex: Long = 0xFF3E63B8,
    val borderColorHex: Long = 0xFFFFFFFF,
    val borderWidthDp: Float = 0f,
    val opacity: Float = 1.0f,
    val zOrder: Int = 1,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val activityKeyframes: List<ActivityKeyframe> = emptyList()
)

enum class PropSourceType {
    BUILT_IN_VECTOR_EMOJI,
    LOCAL_IMAGE_FILE,
    ONLINE_CACHED_IMAGE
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
    val smoothMotion: Boolean = true,
    val zOrder: Int = 2,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val opacity: Float = 1.0f,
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
    val isMuted: Boolean = false,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val animation: LayerAnimationType = LayerAnimationType.NONE,
    val flippedHorizontal: Boolean = false,
    val smoothMotion: Boolean = true,
    val zOrder: Int = 1,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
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
    val isLocked: Boolean = false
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
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val isAutoCaption: Boolean = false
)

enum class AudioSourceType(val label: String) {
    TTS_OFFLINE("Offline Device TTS"),
    TTS_GEMINI("Gemini / Google TTS"),
    TTS_CUSTOM_API("Custom API Audio"),
    VOICE_RECORDING("Mic Voice Recording"),
    VOICEOVER_FILE("Voiceover File"),
    ONLINE_BGM("Copyright-Free BGM"),
    LOCAL_BGM("Local Audio BGM")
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
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val waveformPeaks: List<Float> = emptyList()
)

enum class TtsEngineMode(val label: String, val subtitle: String) {
    DEVICE_OFFLINE("Device Offline TTS", "Built-in Android Hindi/English engine — works 100% offline"),
    GEMINI_API("Gemini AI Voice TTS", "Uses your pasted Gemini API key for expressive Google neural speech"),
    GOOGLE_CLOUD_TTS("Google Cloud TTS", "Uses your pasted Google Cloud API key (hi-IN-Wavenet / Neural2)"),
    CUSTOM_API("Custom Connected API", "Uses any other API key & endpoint you paste and connect")
}

@JsonClass(generateAdapter = true)
data class CustomApiConnection(
    val id: String,
    val name: String,
    val endpointUrl: String,
    val apiKey: String,
    val headerName: String = "Authorization",
    val headerPrefix: String = "Bearer ",
    val modelOrVoiceId: String = "",
    val purpose: String = "TTS / Script / Media",
    val lastTestStatus: String = "Not tested"
)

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
        "Universal hardware-encoded video compatible with VN, CapCut, KineMaster, YouTube & Reels"
    ),
    WEBM_VP8(
        "WebM Video (VP8)",
        "webm",
        "video/webm",
        "Lightweight web-ready VP8 vector animation video"
    ),
    PNG_SEQUENCE_ZIP(
        "PNG Frame Sequence (.zip)",
        "zip",
        "application/zip",
        "Lossless individual 1080p frames for Premiere, After Effects, and Pro editors"
    ),
    PNG_SINGLE_FRAME(
        "High-Res Frame Snapshot (.png)",
        "png",
        "image/png",
        "Exports current playhead frame as crisp 1080p PNG image"
    ),
    AUDIO_M4A_AAC(
        "Mixed Audio Only (.m4a)",
        "m4a",
        "audio/mp4",
        "Exports mixed Voiceover + BGM track in AAC format"
    ),
    AUDIO_WAV_PCM(
        "Lossless Audio Mix (.wav)",
        "wav",
        "audio/wav",
        "Uncompressed 44.1kHz PCM mix of Voiceover + BGM"
    )
}

enum class TimelineSnapMode(val label: String) {
    FREE("FREE"),
    SNAP("SNAP"),
    AUTO_ARRANGE("AUTO ARRANGE")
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

data class OnlineMediaResult(
    val id: String,
    val title: String,
    val creator: String,
    val license: String,
    val sourceProvider: String,
    val previewUrl: String,
    val downloadUrl: String,
    val isAudio: Boolean,
    val durationSec: Float = 0f,
    val localCachedPath: String? = null,
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val assetCategory: OnlineAssetCategory = OnlineAssetCategory.ALL,
    val mimeType: String = "image/png"
)
