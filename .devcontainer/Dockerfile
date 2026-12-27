# Java 25: targetJavaVersion of build.gradle. Gradle comes from the wrapper.
# Xvfb, Mesa and xdotool run a real game client without a screen, to check how the blocks look.
FROM eclipse-temurin:25-jdk-noble
RUN ln -s /opt/java/openjdk/bin/* /usr/local/bin/ \
    && apt-get update \
    && apt-get install -y --no-install-recommends curl unzip zip python3 xvfb xdotool imagemagick x11-utils \
        libgl1 libglx-mesa0 libgl1-mesa-dri libegl1 libopenal1 libxcursor1 libxrandr2 libxi6 libxinerama1 \
        libxkbcommon0 libxkbcommon-x11-0 libflite1 mesa-vulkan-drivers \
    && rm -rf /var/lib/apt/lists/*
