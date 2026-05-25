package com.unict.ids.domain;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;

// estenendo JpaRepository si ottengono gratuitamente tutti i metodi base (save, findById, findAll, count, delete, saveAll)
public interface ProductRepository extends JpaRepository<Product, Long> {
   
    @Query("SELECT DISTINCT p.category FROM Product p ORDER BY p.category")
    List<String> findDistinctCategories();

    List<Product> findAllByOrderByRatingDescIdAsc(Pageable pageable);

    // ricerca per categoria con ordinamento per rating decrescente e id crescente
    List<Product> findByCategoryOrderByRatingDescIdAsc(String category, Pageable pageable);

    // ricerca per categoria con ordinamento per rating decrescente, numero di recensioni decrescente e id crescente
    List<Product> findByCategoryOrderByRatingDescReviewCountDescIdAsc(String category, Pageable pageable);

    // ricerca per categoria con ordinamento per prezzo crescente e id crescente
    List<Product> findByCategoryOrderByPriceAscIdAsc(String category, Pageable pageable);

    // ricerca per categoria con ordinamento per rating decrescente e id crescente
    List<Product> findTop10ByCategoryOrderByRatingDesc(String category);

    // ricerca testuale con paginazione
    List<Product> findByNameContainingIgnoreCase(String keyword, Pageable pageable);

    // ricerca testuale con paginazione
    List<Product> findByDescriptionContainingIgnoreCase(String keyword, Pageable pageable);

    // ricerca per prezzo con ordinamento crescente
    List<Product> findByPriceBetweenOrderByPriceAsc(Double min, Double max);

    // ricerca per prezzo minimo con ordinamento crescente
    List<Product> findByPriceGreaterThanEqualOrderByPriceAsc(Double min);

    //  torna il numero di prodotti per ogni categoria, ordinati per numero di prodotti decrescente
    @Query("SELECT p.category, COUNT(p) FROM Product p GROUP BY p.category ORDER BY COUNT(p) DESC")
    List<Object[]> countByCategory();

    // torna il numero di prodotti per ogni rating
    @Query("SELECT ROUND(p.rating), COUNT(p) FROM Product p GROUP BY ROUND(p.rating) ORDER BY ROUND(p.rating)")
    List<Object[]> countByRating();
}


