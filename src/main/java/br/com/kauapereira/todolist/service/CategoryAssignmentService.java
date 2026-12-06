package br.com.kauapereira.todolist.service;

import br.com.kauapereira.todolist.ai.CategoryOption;
import br.com.kauapereira.todolist.ai.CategorySuggester;
import br.com.kauapereira.todolist.ai.CategorySuggestion;
import br.com.kauapereira.todolist.dto.category.CategoryRequestDTO;
import br.com.kauapereira.todolist.exception.DuplicateResourceException;
import br.com.kauapereira.todolist.model.Owner;
import br.com.kauapereira.todolist.repository.CategoryRepository;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

@AllArgsConstructor
@Service
public class CategoryAssignmentService {

    private static final int MAX_NAME_LENGTH = 50;

    private final CategoryService categoryService;
    private final CategoryRepository categoryRepository;
    private final CategorySuggester suggester;

    public Long resolveCategoryId(String title, String description, Owner owner) {
        List<CategoryOption> options = categoryRepository.findAllByOwnerIdOrderByNameAsc(owner.getId()).stream()
                .map(c -> new CategoryOption(c.getId(), c.getName()))
                .toList();

        return switch (suggester.suggest(title, description, options)) {
            case CategorySuggestion.UseExisting use -> belongsTo(options, use.categoryId()) ? use.categoryId() : null;
            case CategorySuggestion.Create create -> findOrCreate(create.name(), options, owner);
            case CategorySuggestion.None none -> null;
        };
    }

    private boolean belongsTo(List<CategoryOption> options, Long categoryId) {
        return options.stream().anyMatch(o -> o.id().equals(categoryId));
    }

    private Long findOrCreate(String suggestedName, List<CategoryOption> options, Owner owner) {
        String name = suggestedName.trim();
        if (name.isEmpty() || name.length() > MAX_NAME_LENGTH) {
            return null;
        }

        String key = comparisonKey(name);
        return options.stream()
                .filter(o -> comparisonKey(o.name()).equals(key))
                .map(CategoryOption::id)
                .findFirst()
                .orElseGet(() -> createCategory(name, owner));
    }

    private Long createCategory(String name, Owner owner) {
        try {
            return categoryService.createCategory(new CategoryRequestDTO(name), owner).id();
        } catch (DuplicateResourceException e) {
            return null;
        }
    }

    private String comparisonKey(String name) {
        return Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }

}
