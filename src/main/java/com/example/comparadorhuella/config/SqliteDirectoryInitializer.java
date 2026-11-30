package com.example.comparadorhuella.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * Ensures the parent directory for a file-backed SQLite database exists before
 * the JDBC DataSource initializes.
 */
public class SqliteDirectoryInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    private static final Logger log = LoggerFactory.getLogger(SqliteDirectoryInitializer.class);
    private static final String SQLITE_PREFIX = "jdbc:sqlite:";

    @Override
    public void initialize(ConfigurableApplicationContext applicationContext) {
        String url = applicationContext.getEnvironment().getProperty("spring.datasource.url");
        if (url == null || !url.startsWith(SQLITE_PREFIX)) {
            return;
        }

        String target = url.substring(SQLITE_PREFIX.length());
        int queryIdx = target.indexOf('?');
        if (queryIdx >= 0) {
            target = target.substring(0, queryIdx);
        }

        if (target.isBlank() || target.equals(":memory:") || target.startsWith("file:") && url.contains("mode=memory")) {
            return;
        }

        if (target.startsWith("file:")) {
            target = target.substring("file:".length());
        }

        Path dbPath = Path.of(target).toAbsolutePath().normalize();
        Path parent = dbPath.getParent();
        if (parent != null && !Files.exists(parent)) {
            try {
                Files.createDirectories(parent);
                log.info("Created SQLite data directory at {}", parent);
            } catch (IOException e) {
                throw new IllegalStateException("Failed to create SQLite data directory: " + parent, e);
            }
        }
    }
}
