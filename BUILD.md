# RyClient Blocks
Open this folder in IntelliJ IDEA as a Gradle project. Set the project SDK and Gradle JVM to JDK 25. Minecraft 26.3 and Fabric versions are in gradle.properties.

On Windows run `gradlew.bat build` from Command Prompt or `.\gradlew.bat build` in PowerShell. On Linux or macOS run `sh gradlew build`. Look in build/libs. First build requires network access.

Based on meteor-nuker commit 54b82b16bff036d1c418d1a6f5398f52686b45d1 with the local GUI FPS and Blocks updates. Includes the in-menu preview, block browser, Low load mode, and wheat walker. Resources are from RyClient-Blocks.jar with the version placeholder restored.

All 286 production files and four standalone tests compiled with Java 25 and cached dependencies. To repeat the tests run NukerTest, BatchTest, Check and ScanTest from src/test/java with VM option -ea. The Gradle wrapper build and Minecraft launch were not verified here.

The original JAR used a local base build. All 481 production classes were reproduced by name. 32 differed in bytes in RyClient, CraftMacro, CraftPlanner, MacroConfigSections, BazaarAccess and CraftScreen including nested classes. All remaining classes matched.
