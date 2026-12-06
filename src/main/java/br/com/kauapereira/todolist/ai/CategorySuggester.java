package br.com.kauapereira.todolist.ai;

import java.util.List;

public interface CategorySuggester {

    CategorySuggestion suggest(String title, String description, List<CategoryOption> categories);
}
