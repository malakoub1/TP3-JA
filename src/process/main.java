package process;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

public class main {

    static class test {
        final Path file;
        final int occurrences;
        final Map<Integer, String> lines; // lineNo -> text

        test(Path file, int occurrences, Map<Integer, String> lines) {
            this.file = file;
            this.occurrences = occurrences;
            this.lines = lines;
        }
    }

    public static void main(String[] args) throws Exception {

        // Step A: lire les paramètres
        Path dir = Paths.get(args.length > 0 ? args[0] : ".");
        String word = args.length > 1 ? args[1] : "java";

        // Step B: lister les fichiers .txt
        List<Path> files = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir, "*.txt")) {
            for (Path p : ds) {
                if (Files.isRegularFile(p)) files.add(p);
            }
        }

        if (files.isEmpty()) {
            System.out.println("Aucun fichier .txt dans : " + dir.toAbsolutePath());
            return;
        }

        // Step C: analyser chaque fichier
        int total = 0;

        for (Path file : files) {
            test r = analyzeWithProcessBuilder(file, word);
            total += r.occurrences;

            System.out.println("\n=== " + r.file.getFileName() + " ===");
            System.out.println("Occurrences de '" + word + "' : " + r.occurrences);

            if (r.lines.isEmpty()) {
                System.out.println("(Aucune ligne)");
            } else {
                System.out.println("Lignes contenant '" + word + "' :");
                for (var e : r.lines.entrySet()) {
                    System.out.println("  " + e.getKey() + " -> " + e.getValue());
                }
            }
        }

        System.out.println("\nTOTAL occurrences (tous fichiers) = " + total);
    }

    private static test analyzeWithProcessBuilder(Path file, String word) {


        List<String> cmd = Arrays.asList(
                "cmd", "/c",
                "findstr", "/n", "/i",
                word,
                file.toString()
        );

        List<String> outLines = new ArrayList<>();
        List<String> errLines = new ArrayList<>();
        int exitCode = -1;


        try {
            Process p = new ProcessBuilder(cmd).start();

            try (BufferedReader out = new BufferedReader(new InputStreamReader(p.getInputStream()));
                 BufferedReader err = new BufferedReader(new InputStreamReader(p.getErrorStream()))) {

                String line;
                while ((line = out.readLine()) != null) outLines.add(line);
                while ((line = err.readLine()) != null) errLines.add(line);
            }

            exitCode = p.waitFor();

        } catch (Exception e) {
            errLines.add(e.toString());
        }

        if (exitCode != 0 && exitCode != 1) {
            System.err.println("Erreur findstr sur " + file.getFileName() + " : " + errLines);
            return new test(file, 0, new LinkedHashMap<>());
        }

        Pattern linePat = Pattern.compile("^(\\d+):(.*)$");

        Pattern occPat = Pattern.compile("(?iu)(?<!\\p{L})" + Pattern.quote(word) + "(?!\\p{L})");

        int occurrences = 0;
        Map<Integer, String> lines = new LinkedHashMap<>();

        for (String s : outLines) {
            Matcher m = linePat.matcher(s);
            if (m.matches()) {
                int lineNo = Integer.parseInt(m.group(1));
                String text = m.group(2).trim();

                lines.putIfAbsent(lineNo, text);

                Matcher mm = occPat.matcher(text);
                while (mm.find()) {
                    occurrences++;
                }
            }
        }

        return new test(file, occurrences, lines);
    }
}