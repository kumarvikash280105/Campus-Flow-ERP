package com.campusflow.erp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

@SpringBootApplication
@EnableScheduling
public class CampusFlowErpApplication {

    public static void main(String[] args) {
        applyRenderDatabaseUrlIfPresent(System.getenv("DATABASE_URL"), System.getenv("PG_HOST"));
        SpringApplication.run(CampusFlowErpApplication.class, args);
    }

    static void applyRenderDatabaseUrlIfPresent(String databaseUrl, String existingPgHost) {
        if (databaseUrl == null || databaseUrl.isBlank() || (existingPgHost != null && !existingPgHost.isBlank())) {
            return;
        }
        String normalized = databaseUrl.trim();
        if (!normalized.startsWith("postgres://") && !normalized.startsWith("postgresql://")) {
            return;
        }
        URI uri = URI.create(normalized);
        if (uri.getHost() == null || uri.getPath() == null || uri.getPath().length() <= 1) {
            return;
        }
        System.setProperty("PG_HOST", uri.getHost());
        System.setProperty("PG_PORT", String.valueOf(uri.getPort() > 0 ? uri.getPort() : 5432));
        String dbName = uri.getPath().substring(1);
        if (uri.getRawQuery() != null && !uri.getRawQuery().isBlank()) {
            dbName = dbName + "?" + uri.getRawQuery();
        }
        System.setProperty("PG_DB", dbName);
        if (uri.getRawUserInfo() != null && !uri.getRawUserInfo().isBlank()) {
            String[] parts = uri.getRawUserInfo().split(":", 2);
            System.setProperty("PG_USER", URLDecoder.decode(parts[0], StandardCharsets.UTF_8));
            if (parts.length > 1) {
                System.setProperty("PG_PASSWORD", URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
            }
        }
    }
}
