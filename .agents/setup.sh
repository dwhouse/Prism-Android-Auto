#!/usr/bin/env bash
set -euo pipefail

# Allow non-interactive shells that source ~/.bashrc via BASH_ENV to load exports.
sed -i '/case \$- in/,/esac/d' ~/.bashrc 2>/dev/null || true

# :core requires a Java 17 toolchain.
if [ ! -d /usr/lib/jvm/java-17-openjdk-amd64 ]; then
  sudo DEBIAN_FRONTEND=noninteractive apt-get update -qq
  sudo DEBIAN_FRONTEND=noninteractive apt-get install -y -qq openjdk-17-jdk-headless
fi

# Install Android SDK 37 platform and build tools required by :app and :baselineprofile.
ANDROID_SDK_DIR="${ANDROID_HOME:-/opt/android-sdk}"
if [ -d "$ANDROID_SDK_DIR" ] && command -v sdkmanager >/dev/null 2>&1; then
  missing_pkgs=()
  [ -d "$ANDROID_SDK_DIR/platforms/android-37.0" ] || missing_pkgs+=("platforms;android-37.0")
  [ -d "$ANDROID_SDK_DIR/build-tools/37.0.0" ] || missing_pkgs+=("build-tools;37.0.0")
  [ -d "$ANDROID_SDK_DIR/build-tools/36.0.0" ] || missing_pkgs+=("build-tools;36.0.0")

  if [ "${#missing_pkgs[@]}" -gt 0 ]; then
    yes | sdkmanager --licenses >/dev/null 2>&1 || true
    sdkmanager --install "${missing_pkgs[@]}"
  fi
fi

# Route Maven Central through Google's mirror to avoid HTTP 429 rate limits in cloud VMs.
mkdir -p "$HOME/.gradle/init.d"
cat > "$HOME/.gradle/init.d/maven-mirror.gradle" <<'EOF'
def mirrorUrl = "https://maven-central.storage-download.googleapis.com/maven2/"

def rewriteRepos = { repos ->
    repos.all { repo ->
        if (repo instanceof MavenArtifactRepository) {
            def url = repo.url.toString()
            if (url.startsWith("https://repo.maven.apache.org/maven2") ||
                url.startsWith("https://repo1.maven.org/maven2")) {
                repo.setUrl(mirrorUrl)
            }
        }
    }
}

beforeSettings { settings ->
    rewriteRepos(settings.pluginManagement.repositories)
    rewriteRepos(settings.dependencyResolutionManagement.repositories)
}
EOF

# Warm up the Gradle wrapper and resolve core build dependencies.
./gradlew :core:compileKotlin --no-daemon
