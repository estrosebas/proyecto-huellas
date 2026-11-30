import org.gradle.internal.os.OperatingSystem
import org.gradle.language.jvm.tasks.ProcessResources
import org.springframework.boot.gradle.tasks.bundling.BootJar

plugins {
	java
	id("org.springframework.boot") version "3.5.3"
	id("io.spring.dependency-management") version "1.1.7"
}

group = "com.example"
version = "0.1.0"

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(21)
	}
}

repositories {
	mavenCentral()
}

dependencies {
	implementation("org.springframework.boot:spring-boot-starter-web")
	implementation("org.springframework.boot:spring-boot-starter-data-jpa")
	implementation("org.springframework.boot:spring-boot-starter-validation")

	implementation("com.machinezoo.sourceafis:sourceafis:3.18.1")
	implementation("com.fasterxml.jackson.dataformat:jackson-dataformat-cbor")

	// Embedded SQLite database
	implementation("org.xerial:sqlite-jdbc:3.49.1.0")
	implementation("org.hibernate.orm:hibernate-community-dialects")

	testImplementation("org.springframework.boot:spring-boot-starter-test")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

val frontendDir = layout.projectDirectory.dir("frontend")
val frontendDistDir = frontendDir.dir("dist")
val skipFrontend = providers.gradleProperty("skipFrontend").map { it.toBoolean() }.orElse(false)
val usePrebuiltFrontend = providers.gradleProperty("usePrebuiltFrontend").map { it.toBoolean() }.orElse(false)

fun npmExecutable(): String = if (OperatingSystem.current().isWindows) "npm.cmd" else "npm"

val npmInstallFrontend by tasks.registering(Exec::class) {
	group = "frontend"
	description = "Installs npm dependencies for the FingerLab Vue + PrimeVue frontend."
	workingDir = frontendDir.asFile
	inputs.file(frontendDir.file("package.json"))
	inputs.file(frontendDir.file("package-lock.json"))
	outputs.dir(frontendDir.dir("node_modules"))
	onlyIf { !skipFrontend.get() && !usePrebuiltFrontend.get() && !frontendDir.dir("node_modules").asFile.exists() }
	commandLine(npmExecutable(), "ci")
}

val buildFrontend by tasks.registering(Exec::class) {
	group = "frontend"
	description = "Typechecks and builds the FingerLab Vue + PrimeVue production bundle."
	dependsOn(npmInstallFrontend)
	workingDir = frontendDir.asFile
	inputs.dir(frontendDir.dir("src"))
	inputs.file(frontendDir.file("index.html"))
	inputs.file(frontendDir.file("package.json"))
	inputs.file(frontendDir.file("vite.config.ts"))
	inputs.file(frontendDir.file("tsconfig.json"))
	outputs.dir(frontendDistDir)
	onlyIf { !skipFrontend.get() && !usePrebuiltFrontend.get() }
	commandLine(npmExecutable(), "run", "build:check")
}

tasks.named<ProcessResources>("processResources") {
	dependsOn(buildFrontend)
	from(layout.projectDirectory.dir(".github/workflows")) {
		include("*.yml", "*.yaml")
		into("workflows")
	}
	if (!skipFrontend.get()) {
		from(frontendDistDir) {
			into("static")
		}
	}
}

tasks.named<BootJar>("bootJar") {
	archiveBaseName.set("fingerlab")
}

tasks.named<Jar>("jar") {
	enabled = false
}

tasks.withType<Test> {
	useJUnitPlatform()
}
