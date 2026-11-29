package com.restauranthub;

import com.restauranthub.category.Category;
import com.restauranthub.category.CategoryRepository;
import com.restauranthub.food.Food;
import com.restauranthub.food.FoodRepository;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class FlywayMigrationTest {

    @Autowired(required = false)
    private Flyway flyway;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private FoodRepository foodRepository;

    @Test
    @DisplayName("Verify Flyway bean is present and V13 migration has executed")
    void testFlywayMigration() {
        assertNotNull(flyway, "Flyway bean should be auto-configured by Spring Boot");
        flyway.migrate();
        assertNotNull(flyway.info().current());
        String currentVersion = flyway.info().current().getVersion().getVersion();
        System.out.println("Flyway current version: " + currentVersion);
        org.junit.jupiter.api.Assertions.assertEquals("13", currentVersion);
        assertTrue(flyway.info().applied().length > 0);
    }

    @Test
    @DisplayName("Verify V13 catalog category correction: Starters category and reassigned food items")
    void testV13CatalogCategoryCorrection() {
        // 1. Starters category must exist and be active
        Optional<Category> startersOpt = categoryRepository.findBySlug("starters");
        assertTrue(startersOpt.isPresent(), "Category with slug 'starters' must exist after V13 migration");
        assertTrue(startersOpt.get().getActive(), "Starters category must be active");
        assertEquals("Starters", startersOpt.get().getName());

        // 2. csrf-check category must be inactive if present
        Optional<Category> csrfOpt = categoryRepository.findBySlug("csrf-check");
        csrfOpt.ifPresent(category -> assertFalse(category.getActive(), "Category 'csrf-check' must be inactive if present"));

        // 3. 'Smoky BBQ Glazed Wings' must belong to 'starters'
        List<Food> startersFoods = foodRepository.findByCategorySlug("starters");
        assertTrue(startersFoods.stream().anyMatch(f -> "Smoky BBQ Glazed Wings".equals(f.getName())),
                "'Smoky BBQ Glazed Wings' should be assigned to 'starters' category");

        // 4. 'Crispy Paneer Tikka Wrap' must belong to 'starters'
        assertTrue(startersFoods.stream().anyMatch(f -> "Crispy Paneer Tikka Wrap".equals(f.getName())),
                "'Crispy Paneer Tikka Wrap' should be assigned to 'starters' category");
    }
}
