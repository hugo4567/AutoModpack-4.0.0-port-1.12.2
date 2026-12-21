plugins {
    java
}

base {
    archivesName = property("mod_id") as String + "-" + project.name
    version =  property("mod_version") as String
    group = property("mod_group") as String
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(project(":core"))

    // our needed dependencies
    implementation("com.google.code.gson:gson:2.8.0")
    implementation("org.apache.logging.log4j:log4j-api:2.8.1")
    implementation("org.apache.logging.log4j:log4j-core:2.8.1")
    implementation("org.tomlj:tomlj:1.1.1")
}

java {
    // 1.12.2 needs Java 8
    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8

    withSourcesJar()
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}