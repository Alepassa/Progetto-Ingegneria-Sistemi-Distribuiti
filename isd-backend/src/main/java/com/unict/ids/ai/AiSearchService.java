package com.unict.ids.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.unict.ids.assembler.ProductAssembler;
import com.unict.ids.domain.Product;
import com.unict.ids.domain.ProductRepository;
import com.unict.ids.dto.ProductDTO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
public class AiSearchService {

    @Value("${groq.api-key}")
    private String apiKey;

    private final ProductRepository productRepo;
    private final ProductAssembler productAssembler;
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newHttpClient();

    // Stop-words: parole troppo comuni da ignorare in fase di estrazione keyword
    private static final Set<String> STOP_WORDS = Set.of(
        "suggest", "me", "a", "an", "the", "i", "want", "need", "looking",
        "for", "please", "can", "you", "find", "get", "buy", "show", "give",
        "consigliami", "un", "una", "il", "la", "lo", "di", "del", "della",
        "dei", "degli", "delle", "che", "ho", "voglio", "cerco", "mi", "per",
        "con", "sotto", "sopra", "and", "or", "with", "under", "over"
    );

    public AiSearchService(ProductRepository productRepo, ProductAssembler productAssembler) {
        this.productRepo = productRepo;
        this.productAssembler = productAssembler;
    }

    // dato un input in linguaggio naturale, restituisce
    // il prodotto migliore secondo Groq Llama-3.1-8b-instant
    public ProductDTO findBestMatch(String query) throws Exception {
        List<Product> candidates = buildCandidates(query);
        if (candidates.isEmpty()) throw new RuntimeException("Nessun prodotto trovato nel catalogo");

        // Costruzione della "tabella" prodotti da mandare al LLM
        StringBuilder productList = new StringBuilder();
        for (Product p : candidates) {
            productList.append("ID:").append(p.getId())
                .append(" | ").append(p.getName())
                .append(" | £").append(p.getPrice())
                .append(" | ").append(p.getCategory());
            if (p.getDescription() != null && !p.getDescription().isBlank()) {
                productList.append(" | ").append(
                    p.getDescription().substring(0, Math.min(150, p.getDescription().length())));
            }
            productList.append("\n");
        }

        String prompt = "The user is looking for: \"" + query + "\"\n\n" +
            "Available products:\n" + productList +
            "\nReply with ONLY the numeric ID of the product that best matches " +
            "the user's request, considering name, category, price and description. " +
            "No other text, just the number.";

        // Costruzione del JSON di richiesta per l'API Groq
        ObjectNode userMsg = mapper.createObjectNode();
        userMsg.put("role", "user");
        userMsg.put("content", prompt);

        ArrayNode messages = mapper.createArrayNode();
        messages.add(userMsg);

        ObjectNode body = mapper.createObjectNode();
        body.put("model", "llama-3.1-8b-instant");
        body.put("max_tokens", 20);
        body.set("messages", messages);

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("https://api.groq.com/openai/v1/chat/completions"))
            .header("Authorization", "Bearer " + apiKey)
            .header("content-type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
            .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new RuntimeException("Groq HTTP " + response.statusCode() + ": " + response.body());
        }

        // Parsing della risposta: vogliamo solo il numero
        ObjectNode responseJson = (ObjectNode) mapper.readTree(response.body());
        String text = responseJson.get("choices").get(0).get("message").get("content").asText().trim();
        String digits = text.replaceAll("[^0-9]", "");

        // Fallback se la risposta non è parseable: torna il primo candidato
        if (digits.isBlank()) return productAssembler.toDTO(candidates.get(0));

        long productId = Long.parseLong(digits);
        return candidates.stream()
            .filter(p -> p.getId().equals(productId))
            .findFirst()
            .map(productAssembler::toDTO)
            .orElse(productAssembler.toDTO(candidates.get(0)));
    }

    // PRE-FILTER: dal DB selezioniamo 25 candidati basandoci sulle
    // keyword della query (così non mandiamo 8.500 prodotti al LLM)
    private List<Product> buildCandidates(String query) {
        // 1. Estrai keyword significative
        List<String> keywords = new ArrayList<>();
        for (String word : query.toLowerCase().split("\\s+")) {
            if (word.length() >= 3 && !STOP_WORDS.contains(word))
                keywords.add(word);
        }

        // 2. Nessuna keyword utile? fallback ai top 25 per rating
        if (keywords.isEmpty()) {
            return productRepo.findAllByOrderByRatingDescIdAsc(PageRequest.of(0, 25));
        }

        PageRequest limit = PageRequest.of(0, 100);

        // 3. Per ogni keyword raccogli gli ID dei prodotti che la contengono
        List<List<Long>> keywordMatches = new ArrayList<>();
        for (String word : keywords) {
            List<Long> ids = new ArrayList<>();
            productRepo.findByNameContainingIgnoreCase(word, limit)
                .forEach(p -> ids.add(p.getId()));
            productRepo.findByDescriptionContainingIgnoreCase(word, limit)
                .forEach(p -> { if (!ids.contains(p.getId())) ids.add(p.getId()); });
            if (!ids.isEmpty()) keywordMatches.add(ids);
        }

        if (keywordMatches.isEmpty()) {
            return productRepo.findAllByOrderByRatingDescIdAsc(PageRequest.of(0, 25));
        }

        // 4. Intersezione: prodotti che matchano TUTTE le keyword → più rilevanti
        List<Long> intersection = new ArrayList<>(keywordMatches.get(0));
        for (int i = 1; i < keywordMatches.size(); i++) {
            intersection.retainAll(keywordMatches.get(i));
        }

        // 5. Se l'intersezione è abbastanza piena la usiamo; altrimenti l'unione
        List<Long> candidateIds;
        if (intersection.size() >= 3) {
            candidateIds = intersection;
        } else {
            List<Long> union = new ArrayList<>(keywordMatches.get(0));
            for (int i = 1; i < keywordMatches.size(); i++) {
                for (Long id : keywordMatches.get(i)) {
                    if (!union.contains(id)) union.add(id);
                }
            }
            // I prodotti dell'intersezione vanno in cima
            for (Long id : intersection) {
                union.remove(id);
                union.add(0, id);
            }
            candidateIds = union;
        }

        return productRepo.findAllById(candidateIds.stream().limit(25).toList());
    }
}