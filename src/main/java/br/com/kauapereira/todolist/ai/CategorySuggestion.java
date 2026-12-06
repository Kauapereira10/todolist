package br.com.kauapereira.todolist.ai;

public sealed interface CategorySuggestion {

    record UseExisting(Long categoryId) implements CategorySuggestion {}
    record Create(String name) implements CategorySuggestion {}
    record None() implements CategorySuggestion {}
}
