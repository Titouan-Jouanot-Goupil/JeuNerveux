#!/bin/bash
# played.sh: a build while the game runs must not stop it. Starts a stand-in for the game with gradlew run, writes over gdx.jar in place
# as a build does, and lets it read on (about 10 s). Says FAILED for each file it cannot read any more
D="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"; cd "$D/../.." || exit 1; T="$D/../../build/played"; J=gdx/build/libs/gdx.jar
rm -rf "$T"; mkdir -p "$T"; ./gradlew -q :gdx:jar :core:jar && "$JAVA_HOME/bin/javac" -d "$T" "$D/Played.java" && cp $J "$T/keep.jar" || exit 1
echo "gradle.projectsEvaluated { g -> g.rootProject.project(':desktop-gdx').tasks.named('run') { mainClass = 'Played'; classpath += g.rootProject.files('$T') } }" > "$T/init.gradle"
./gradlew -q -I "$T/init.gradle" :desktop-gdx:run "-Djn.built=$T/built" > "$T/log" 2>&1 & game=$!
while [ ! -f "$T/built.ready" ] && kill -0 $game 2>/dev/null; do sleep 0.3; done
cat core/build/libs/core.jar > $J; touch "$T/built"; wait $game; cat "$T/keep.jar" > $J
grep PLAYED "$T/log" || cat "$T/log"; ! grep -q FAILED "$T/log" && [ "$(grep -c "PLAYED after" "$T/log")" = 3 ]
