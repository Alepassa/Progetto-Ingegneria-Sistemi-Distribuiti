package com.unict.ids.loader;
import com.unict.ids.domain.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;

// commandline runner avvia il metodo run all'avvio dell'applicazione, qui usato per popolare il DB con i dati dei prodotti e recensioni solo la prima volta
@Component
public class ProductLoader implements CommandLineRunner {

    // regex per righe valide
    private static final Pattern RIGA_VALIDA = Pattern.compile("^\\d+,[0-9a-f]{32},");
    private final ProductRepository productRepo;
    private final ReviewRepository reviewRepo;

    public ProductLoader(ProductRepository productRepo, ReviewRepository reviewRepo) {
        this.productRepo = productRepo;
        this.reviewRepo = reviewRepo;
    }

    @Override
    public void run(String... args) throws Exception {
        if (productRepo.count() > 0) {
            System.out.println("[Loader] DB già popolato, skip.");
            return;
        }

        List<Review> batch = new ArrayList<>();
        Set<String> seenReviews = new HashSet<>();
        Map<Long, Product> productById = new LinkedHashMap<>();
        Map<Long, List<Double>> ratingsPerProduct = new LinkedHashMap<>();
        int countProdotti = 0, countReview = 0;

        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                Objects.requireNonNull(getClass().getResourceAsStream("/prodotti_amazon.csv")),StandardCharsets.UTF_8))) {

            br.readLine(); // salta intestazione
            String record;
            while ((record = leggiRecord(br)) != null) {
                if (!RIGA_VALIDA.matcher(record).find()) continue;
                String[] col = splitRiga(record);

                Product p = creaProdotto(col);
                if (p == null) continue;
                productRepo.save(p);
                countProdotti++;
                productById.put(p.getId(), p);
                ratingsPerProduct.put(p.getId(), new ArrayList<>());

                if (col.length >= 17 && !col[16].isBlank()) {
                    for (String raw : col[16].split("\\|")) {
                        Review r = parseReview(raw.trim(), p);
                        if (r == null) continue;
                        String key = r.getUsername() + ":" + p.getId();
                        if (seenReviews.add(key)) {
                            batch.add(r);
                            ratingsPerProduct.get(p.getId()).add(r.getRating());
                            countReview++;
                        }
                    }
                    if (batch.size() >= 500) { reviewRepo.saveAll(batch); batch.clear(); }
                }
            }
        }
        if (!batch.isEmpty()) reviewRepo.saveAll(batch);

        // Ricalcola rating e reviewCount basandosi sulle recensioni effettivamente caricate
        for (Map.Entry<Long, List<Double>> entry : ratingsPerProduct.entrySet()) {
            List<Double> ratings = entry.getValue();
            if (ratings.isEmpty()) continue;
            Product p = productById.get(entry.getKey());
            double avg = ratings.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
            p.setRating(Math.round(avg * 10.0) / 10.0);
            p.setReviewCount(ratings.size());
            productRepo.save(p);
        }
        System.out.println("[Loader] Prodotti: " + countProdotti + " | Recensioni: " + countReview);
    }

    // Legge un record CSV completo, anche se spalmato su più righe (campi multi-riga tra virgolette)
    private String leggiRecord(BufferedReader br) throws Exception {
        StringBuilder buffer = new StringBuilder();
        int quotes = 0;
        String line;
        while ((line = br.readLine()) != null) {
            for (char c : line.toCharArray()) if (c == '"') quotes++;
            if (buffer.length() > 0) buffer.append(' ');
            buffer.append(line);
            if (quotes % 2 == 0) return buffer.toString();
        }
        return buffer.length() > 0 ? buffer.toString() : null;
    }

    private Product creaProdotto(String[] col) {
        if (col.length < 12) return null;
        try {
            Product p = new Product();
            p.setName(tronca(col[2], 200));
            p.setBrand(tronca(col[3], 120));
            p.setPrice(Double.parseDouble(col[4].replace("£", "").replace(",", "").trim()));
            p.setReviewCount(col[6].isBlank() ? 0 : Integer.parseInt(col[6].replace(",", "").trim()));
            p.setRating(Double.parseDouble(col[8].trim().split(" ")[0]));
            p.setCategory(col[9].contains(">") ? col[9].split(">")[0].trim() : col[9].trim());
            p.setDescription(tronca(col[11], 2000));
            return p;
        } catch (Exception e) { return null; }
    }

    private Review parseReview(String raw, Product product) {
        if (raw.isBlank()) return null;
        String[] parts = raw.split(" // ");
        String title = parts[0].replaceAll("\\*+", "").trim();
        if (title.isBlank()) return null;

        // scarta se manca o non valido il rating
        if (parts.length < 2) return null;
        double rating;
        try { rating = Double.parseDouble(parts[1].trim()); }
        catch (NumberFormatException e) { return null; }
        if (rating < 1.0 || rating > 5.0) return null;

        String username = "amazon_user";
        StringBuilder body = new StringBuilder();
        for (int i = 3; i < parts.length; i++) {
            String part = parts[i].trim();
            if (part.startsWith("By ") && part.length() > 3)
                username = part.substring(3).trim();
            else if (!part.equals("By") && !part.matches("\\d+ of \\d+ people.*")) {
                if (body.length() > 0) body.append(" ");
                body.append(part);
            }
        }

        username = username.replaceFirst("(?s)\\s+on\\s+.*$", "").trim();
        if (username.isBlank()) username = "amazon_user";

        Review r = new Review();
        r.setProduct(product);
        r.setUsername(tronca(username, 100));
        r.setBody(tronca(body.length() > 0 ? title + " — " + body : title, 2000));
        r.setRating(rating);
        r.setCreatedAt(LocalDateTime.now());
        return r;
    }

    private String[] splitRiga(String line) {
        List<String> campi = new ArrayList<>();
        StringBuilder campo = new StringBuilder();
        boolean inQuote = false;
        for (char c : line.toCharArray()) {
            if (c == '"') inQuote = !inQuote;
            else if (c == ',' && !inQuote) { campi.add(campo.toString()); campo = new StringBuilder(); }
            else campo.append(c);
        }
        campi.add(campo.toString());
        return campi.toArray(new String[0]);
    }

    private String tronca(String s, int max) {
        s = s == null ? "" : s.trim();
        return s.length() > max ? s.substring(0, max) : s;
    }
}