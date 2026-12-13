plugins{id("com.android.application");id("org.jetbrains.kotlin.android")}
android{
 namespace="pk.civic.autodash";compileSdk=34
 defaultConfig{applicationId="pk.civic.autodash";minSdk=26;targetSdk=34;versionCode=1;versionName="1.0"}
 compileOptions{sourceCompatibility=JavaVersion.VERSION_17;targetCompatibility=JavaVersion.VERSION_17}
 kotlinOptions{jvmTarget="17"}
}
dependencies{implementation("androidx.car.app:app:1.4.0")}
