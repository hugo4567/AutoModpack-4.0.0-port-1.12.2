package pl.skidam.automodpack_core.utils;

import pl.skidam.automodpack_core.GlobalVariables;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Collectors;

public class WildCards {
    private final List<String> wildcards;
    private final Set<Path> matches;
    private final Map<String, Path> wildcardMatches = new HashMap<>();

    public WildCards(List<String> wildcards, Set<Path> matches) {
        this.wildcards = wildcards;
        this.matches = matches;
    }

    public Map<String, Path> getWildcardMatches() {
        return wildcardMatches;
    }

    public boolean isMatch(String file) {
        for (String wildCardString : wildcards) {
            boolean blackListed = wildCardString.startsWith("!");
            String wildcard = blackListed ? wildCardString.substring(1) : wildCardString;
            boolean startsWithSlash = wildcard.startsWith("/");

            if (startsWithSlash) {
                wildcard = wildcard.substring(1);
            }

            Path wildcardPath = Paths.get(wildcard);

            // If wildcard is a directory
            if (wildcard.endsWith("/")) {
                wildcardPath = Paths.get(wildcard.substring(0, wildcard.length() - 1));
            }

            // If wildcard is a file
            if (wildcard.contains("*")) {
                String formattedPath = CustomFileUtils.formatPath(Paths.get(file));

                if (startsWithSlash) {
                    formattedPath = formattedPath.startsWith("/") ? formattedPath.substring(1) : formattedPath;
                }

                Path path = Paths.get(formattedPath);

                if (Files.exists(path)) {
                    GlobalVariables.LOGGER.debug("Path: {} wildcard: {} startsWithSlash: {} blackListed: {}", path, wildcard, startsWithSlash, blackListed);

                    try {
                        List<Path> files = Files.list(path).collect(Collectors.toList());

                        for (Path f : files) {
                            String fileName = f.getFileName().toString();
                            if (fileName.matches(wildcard.replace("*", ".*"))) {
                                if (blackListed) {
                                    matches.remove(f);
                                    wildcardMatches.remove(fileName);
                                } else {
                                    matches.add(f);
                                    wildcardMatches.put(fileName, f);
                                }
                            }
                        }
                    } catch (IOException e) {
                        GlobalVariables.LOGGER.error("Error while listing files", e);
                    }
                }
            } else {
                String formattedPath = CustomFileUtils.formatPath(Paths.get(file));

                if (startsWithSlash) {
                    formattedPath = formattedPath.startsWith("/") ? formattedPath.substring(1) : formattedPath;
                }

                if (formattedPath.equals(wildcard)) {
                    if (blackListed) {
                        GlobalVariables.LOGGER.debug("File {} is excluded! Skipping...", formattedPath);
                        return false;
                    }
                    GlobalVariables.LOGGER.debug("File {} matches!", formattedPath);
                    return true;
                }
            }
        }

        if (!wildcards.isEmpty()) {
            GlobalVariables.LOGGER.debug("* NOT found in wildcard: {} file: {}", wildcards, file);
            return false;
        }

        GlobalVariables.LOGGER.debug("* found in wildcard: {} file: {}", wildcards, file);
        return true;
    }
}
