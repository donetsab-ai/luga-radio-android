# R8 / ProGuard rules for the release build (release has isMinifyEnabled + isShrinkResources on).
#
# Needed because Google Play reported the DEX optimisation as "Low" (0% obfuscation, no R8
# metadata) while the bundle shipped 55.7 MB of uncompressed DEX (mostly unused
# material-icons-extended classes). Anything reached only through reflection or through the
# WebView JavaScript bridge has to be kept explicitly below.

# --- WebView JavaScript bridge -----------------------------------------------------------------
# GoogleSignInDialog adds an anonymous object as JavaScript interface ("AndroidGoogle"); the JS in
# the loaded HTML calls onCredential()/onError() by name, so those methods must survive renaming.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# --- Reflection on framework audio effects (RadioService) --------------------------------------
# DynamicsProcessing is created with Class.forName("android.media.audiofx.DynamicsProcessing...")
# and driven through getMethod()/getConstructor(). Those are framework classes (not in the app
# DEX), so only the class names must not be rewritten - they are string literals, nothing to keep.
# The app's own helper is called directly, nothing to keep either.

# --- Media3 / ExoPlayer / MediaSession ---------------------------------------------------------
# media3-session resolves the MediaLibraryService / MediaBrowserService implementation by name from
# the manifest; AGP's manifest merger already adds keep rules for manifest-referenced components,
# and media3 / guava ship their own consumer rules. Add the two service actions explicitly so the
# voice search entry point and the Android Auto browse tree keep working.
-keep class lradio.app.RadioService { <init>(); }

# --- Kotlin / Compose --------------------------------------------------------------------------
# Compose runtime finds @Composable lambdas and the Composer through its own rules shipped with
# the Compose libraries; keep the ViewModel-free reflection-free code untouched.

# Silence R8 "missing classes" warnings for optional annotations that are compile-time only.
-dontwarn javax.annotation.**
-dontwarn org.checkerframework.**
