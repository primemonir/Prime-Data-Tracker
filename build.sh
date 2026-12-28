#!/bin/bash
export JAVA_HOME=$HOME/workspace/toolchain/jdk-17.0.21.1+2
export GRADLE_USER_HOME=$HOME/workspace/toolchain/gradle-home
export ANDROID_HOME=$HOME/workspace/toolchain/android-sdk
cd $HOME/workspace/prime-data-app
exec $JAVA_HOME/bin/java -Xmx1536m -Dfile.encoding=UTF-8 \
  -javaagent:$HOME/workspace/toolchain/gradle-9.9.3/lib/agents/gradle-instrumentation-agent-9.9.3.jar \
  -cp $HOME/workspace/toolchain/gradle-9.9.3/lib/gradle-launcher-9.9.3.jar \
  org.gradle.launcher.GradleMain --no-daemon --offline "$@"
