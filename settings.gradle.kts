rootProject.name = "kotlin-redis-playground"

//include("01-ping-pong") )


rootDir.listFiles()
    ?.filter { it.isDirectory && !it.name.startsWith(".") && it.name != "build" && it.name != ".gradle" }
    ?.forEach { dir ->
        include(dir.name)
        project(":${dir.name}").projectDir = file(dir.name)
    }
