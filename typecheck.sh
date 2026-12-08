#!/bin/bash
# Local kotlinc type-check for the KaiRox 2.0 sources.
# Reuses the kcheck-14 compiler/classpath environment; the old project was
# checked against hand-made com.example R/BuildConfig stubs, so this script
# first compiles equivalent stubs for io.github.dipu69_star.kairox (only the
# fields the sources actually reference) and puts them on the classpath.
set -u
export JAVA_HOME=$HOME/workspace/android-build/jdk
export PATH=$JAVA_HOME/bin:$PATH
KC=~/workspace/kcheck-14
REPO=~/workspace/kairox-app
OUT=${1:-/tmp/kcheck2-out}
LOG=${2:-/tmp/kcheck2.log}
STUBS=/tmp/kcheck2-stubs
mkdir -p "$OUT" "$STUBS/src/io/github/dipu69_star/kairox" "$STUBS/classes"
cat > "$STUBS/src/io/github/dipu69_star/kairox/Stubs.kt" <<'EOF'
package io.github.dipu69_star.kairox

object R {
    object string {
        const val app_name: Int = 1
        const val default_web_client_id: Int = 2
        const val download_channel_name: Int = 3
        const val firestore_database_id: Int = 4
    }
    object drawable {
        const val ic_anifam_logo: Int = 1
        const val ic_notification: Int = 2
    }
}

object BuildConfig {
    const val DEBUG: Boolean = true
    const val APPLICATION_ID: String = "io.github.dipu69_star.kairox"
    const val BUILD_TYPE: String = "debug"
    const val VERSION_CODE: Int = 28
    const val VERSION_NAME: String = "2.0.0"
}
EOF
java -cp "$KC/deps/kotlin-compiler.jar:$KC/deps/kotlin-stdlib.jar:$KC/deps/coroutines-core.jar:$KC/deps/jb-annotations.jar" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -cp "$KC/deps/kotlin-stdlib.jar" \
  -d "$STUBS/classes" \
  "$STUBS/src/io/github/dipu69_star/kairox/Stubs.kt" > /tmp/kcheck2-stubs.log 2>&1 || { echo "stub compile failed"; cat /tmp/kcheck2-stubs.log; exit 1; }
cd "$REPO" || exit 1
find app/src/main/java -name "*.kt" | sort > /tmp/kcheck2-sources.txt
java -cp "$KC/deps/kotlin-compiler.jar:$KC/deps/kotlin-stdlib.jar:$KC/deps/coroutines-core.jar:$KC/deps/jb-annotations.jar" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -cp "$STUBS/classes:$(cat "$KC/cp.txt")" \
  -Xplugin="$KC/deps/compose-plugin.jar" \
  -d "$OUT" \
  @/tmp/kcheck2-sources.txt > "$LOG" 2>&1
echo "exit=$?"
grep -c "error:" "$LOG" | sed 's/^/errors=/'
grep "error:" "$LOG" | head -40
