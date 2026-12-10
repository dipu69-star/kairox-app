package io.github.dipu69_star.kairox.desktop

/**
 * KaiRox desktop configuration.
 *
 * The desktop app talks to the SAME Firebase project as the Android app
 * (kairox-782bb) over REST — there is no Firebase SDK for desktop JVM.
 * The API key is the client key from the Android app's google-services.json;
 * it is a public client identifier (the Android app ships with it too).
 * Access control lives in the Firestore security rules, not in this key.
 */
object Config {
    val PROJECT_ID: String = "kairox-782bb"
    val API_KEY: String = "AIzaSyCQAwJQsERspchPavEyBE8CG9ASHF-cdcs"

    val FIRESTORE_BASE: String =
        "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/(default)/documents"

    val IDENTITY_TOOLKIT_BASE: String = "https://identitytoolkit.googleapis.com/v1"
    val SECURE_TOKEN_URL: String = "https://securetoken.googleapis.com/v1/token"
}
