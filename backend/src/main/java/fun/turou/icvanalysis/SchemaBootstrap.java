package fun.turou.icvanalysis;

import fun.turou.icvanalysis.internal.util.LocalEnvUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class SchemaBootstrap {
    public static void main(String[] args) throws SQLException, IOException {
    String jdbcUrl = args.length > 0 ? args[0]
        : LocalEnvUtils.get("DATABASE_URL",
            "jdbc:mysql://localhost:3306/icvanalysis?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
    String username = args.length > 1 ? args[1] : LocalEnvUtils.get("DATABASE_USERNAME", "root");
    String password = args.length > 2 ? args[2] : LocalEnvUtils.get("DATABASE_PASSWORD", "");

        String sqlContent = Files.readString(Path.of("sql", "rbac_export_schema.sql"));
        List<String> statements = splitStatements(sqlContent);

        try (Connection connection = DriverManager.getConnection(jdbcUrl, username, password);
                Statement statement = connection.createStatement()) {
            for (String sql : statements) {
                statement.execute(sql);
            }
        }

        System.out.println("RBAC and export schema initialized.");
    }

    private static List<String> splitStatements(String sqlContent) {
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inSingleQuote = false;
        boolean inDoubleQuote = false;

        for (int index = 0; index < sqlContent.length(); index++) {
            char currentChar = sqlContent.charAt(index);
            char nextChar = index + 1 < sqlContent.length() ? sqlContent.charAt(index + 1) : '\0';

            if (!inSingleQuote && !inDoubleQuote && currentChar == '-' && nextChar == '-') {
                while (index < sqlContent.length() && sqlContent.charAt(index) != '\n') {
                    index++;
                }
                continue;
            }

            if (currentChar == '\'' && !inDoubleQuote) {
                inSingleQuote = !inSingleQuote;
            } else if (currentChar == '"' && !inSingleQuote) {
                inDoubleQuote = !inDoubleQuote;
            }

            if (currentChar == ';' && !inSingleQuote && !inDoubleQuote) {
                String statement = current.toString().trim();
                if (!statement.isEmpty()) {
                    statements.add(statement);
                }
                current.setLength(0);
                continue;
            }

            current.append(currentChar);
        }

        String trailing = current.toString().trim();
        if (!trailing.isEmpty()) {
            statements.add(trailing);
        }

        return statements;
    }
}