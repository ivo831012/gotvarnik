// Проверка на четенето на документи от Drive на обикновена Java (без Android): същият код от app/data.
plugins { kotlin("jvm") version "2.0.21"; application }
repositories { mavenCentral() }
dependencies { implementation("org.json:json:20240303") }
application {
    mainClass.set("MainKt")
    // малко памет нарочно: 150 документа по няколко MB не бива да я препълнят
    applicationDefaultJvmArgs = listOf("-Xmx64m", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8")
}
sourceSets { main { kotlin.srcDirs("src", "../../app/src/main/java/bg/anastasov/gotvarnik/data"); kotlin.exclude("**/Store.kt", "**/Importer.kt") } }
