package br.com.kauapereira.todolist.service;

import br.com.kauapereira.todolist.dto.category.CategoryRequestDTO;
import br.com.kauapereira.todolist.dto.category.CategoryResponseDTO;
import br.com.kauapereira.todolist.exception.CategoryInUseException;
import br.com.kauapereira.todolist.exception.DuplicateResourceException;
import br.com.kauapereira.todolist.exception.ResourceNotFoundException;
import br.com.kauapereira.todolist.mappers.CategoryMapper;
import br.com.kauapereira.todolist.model.Category;
import br.com.kauapereira.todolist.model.Owner;
import br.com.kauapereira.todolist.repository.CategoryRepository;
import br.com.kauapereira.todolist.repository.TaskRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;


import java.util.List;
import java.util.Optional;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Teste para servico de categorias")
class CategoryServiceTest {

    @InjectMocks
    private CategoryService categoryService;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private CategoryMapper categoryMapper;

    @Mock
    private TaskRepository taskRepository;

    @Test
    @DisplayName("createCategory: normaliza o nome, salva e devolve o DTO do mapper")
    void createCategory_nameWithSpaces_trimsSavesAndReturnsDto() {
        // Arrange
        Owner owner = Owner.create();
        CategoryRequestDTO requestDTO = new CategoryRequestDTO(" Estudos ");
        CategoryResponseDTO expected = new CategoryResponseDTO(1L, "Estudos");

        when(categoryRepository.existsByNameAndOwnerId("Estudos", owner.getId())).thenReturn(false);
        when(categoryRepository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));
        when(categoryMapper.toDto(any(Category.class))).thenReturn(expected);

        // Act
        CategoryResponseDTO result = categoryService.createCategory(requestDTO, owner);

        // Assert
        assertSame(expected, result);

        ArgumentCaptor<Category> captor = ArgumentCaptor.forClass(Category.class);
        verify(categoryRepository).save(captor.capture());
        assertEquals("Estudos", captor.getValue().getName());
        assertSame(owner, captor.getValue().getOwner());

    }

    @Test
    @DisplayName("createCategory: lança conflito e não grava quando o nome já existe para o dono")
    void createCategory_nameDuplicate_dontSave() {
        Owner owner = Owner.create();
        CategoryRequestDTO requestDTO = new CategoryRequestDTO("Estudos ");
        when(categoryRepository.existsByNameAndOwnerId("Estudos", owner.getId())).thenReturn(true);

        // Act + Assert
        DuplicateResourceException ex = assertThrows(DuplicateResourceException.class,
                () -> categoryService.createCategory(requestDTO, owner));

        assertEquals("Category already exists: Estudos", ex.getMessage());
        verify(categoryRepository, never()).save(any());
        verifyNoInteractions(categoryMapper);
    }

    @Test
    @DisplayName("getAllCategories: devolve os DTOs na mesma ordem em que o repository entregou")
    void getAllCategories_ownerWithCategories_returnsMappedListInOrder() {

        Owner owner = Owner.create();
        Category first = new Category("Estudos", owner);
        Category second = new Category("Trabalho", owner);
        CategoryResponseDTO firstDto = new CategoryResponseDTO(1L, "Estudos");
        CategoryResponseDTO secondDto = new CategoryResponseDTO(2L, "Trabalho");

        when(categoryRepository.findAllByOwnerIdOrderByNameAsc(owner.getId())).thenReturn(List.of(first, second));
        when(categoryMapper.toDto(first)).thenReturn(firstDto);
        when(categoryMapper.toDto(second)).thenReturn(secondDto);

        List<CategoryResponseDTO> result = categoryService.getAllCategories(owner);

        assertEquals(2, result.size());
        assertEquals(firstDto, result.get(0));
        assertEquals(secondDto, result.get(1));

    }

    @Test
    @DisplayName("getAllCategories: devolve lista vazia quando o dono não tem categorias")
    void getAllCategories_ownerWithoutCategories_returnsEmptyList() {
        Owner owner = Owner.create();

        when(categoryRepository.findAllByOwnerIdOrderByNameAsc(owner.getId())).thenReturn(List.of());

        List<CategoryResponseDTO> result = categoryService.getAllCategories(owner);

        assertTrue(result.isEmpty());
        verifyNoInteractions(categoryMapper);
    }

    @Test
    @DisplayName("getCategoryById: devolve o DTO quando a categoria é do dono")
    void getCategoryById_found_returnsDto() {
        Long id = 1L;
        Owner owner = Owner.create();
        Category category = new Category("Estudos", owner);
        CategoryResponseDTO expected = new CategoryResponseDTO(id, "Estudos");

        when(categoryRepository.findByIdAndOwnerId(id, owner.getId())).thenReturn(Optional.of(category));
        when(categoryMapper.toDto(category)).thenReturn(expected);

        CategoryResponseDTO result = categoryService.getCategoryById(id, owner);

        assertSame(expected, result);

    }

    @Test
    @DisplayName("getCategoryById: lança não encontrado quando a categoria não é do dono")
    void getCategoryById_notFound_throwsNotFound() {
        Owner owner = Owner.create();
        Long id = 10L;

        when(categoryRepository.findByIdAndOwnerId(id, owner.getId())).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> categoryService.getCategoryById(id, owner));

        verifyNoInteractions(categoryMapper);
    }

    @Test
    @DisplayName("renameCategory: renomeia a categoria do dono quando o novo está livre")
    void renameCategory_freename_renamesAndSaves() {
        Owner owner = Owner.create();
        Long id = 10L;
        Category category = new Category("Estudos", owner);
        CategoryRequestDTO requestDTO = new CategoryRequestDTO(" Faculdade ");
        CategoryResponseDTO expected = new CategoryResponseDTO(id, "Faculdade");

        when(categoryRepository.findByIdAndOwnerId(id, owner.getId())).thenReturn(Optional.of(category));
        when(categoryRepository.existsByNameAndOwnerIdAndIdNot("Faculdade", owner.getId(), id)).thenReturn(false);
        when(categoryRepository.saveAndFlush(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));
        when(categoryMapper.toDto(category)).thenReturn(expected);

        CategoryResponseDTO result = categoryService.renameCategory(id, requestDTO, owner);

        assertSame(expected, result);
        assertEquals("Faculdade", category.getName());
        verify(categoryRepository).saveAndFlush(category);

    }

   @Test
   @DisplayName("renameCategory: lança conflito e não salva quando o nome já é de outra categoria")
   void renameCategory_duplicateName_throwsAndDoesNotSave() {
        Long id = 10L;
        Owner owner = Owner.create();
        Category category = new Category("Estudos", owner);
        CategoryRequestDTO requestDTO = new CategoryRequestDTO("Trabalho ");

        when(categoryRepository.findByIdAndOwnerId(id, owner.getId())).thenReturn(Optional.of(category));
        when(categoryRepository.existsByNameAndOwnerIdAndIdNot("Trabalho", owner.getId(), id)).thenReturn(true);

        assertThrows(DuplicateResourceException.class,
                () -> categoryService.renameCategory(id, requestDTO, owner));

        assertEquals("Estudos", category.getName());
        verify(categoryRepository, never()).saveAllAndFlush(any());
   }

    @Test
    @DisplayName("renameCategory: lança não encontrado e nem checa duplicidade quando a categoria não é do dono")
    void renameCategory_notFound_throwsAndSkipsDuplicateCheck(){

        Long id = 10L;
        Owner owner = Owner.create();
        CategoryRequestDTO requestDTO = new CategoryRequestDTO("Faculdade");
        when(categoryRepository.findByIdAndOwnerId(id, owner.getId())).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> categoryService.renameCategory(id, requestDTO, owner));

        verify(categoryRepository, never()).existsByNameAndOwnerIdAndIdNot(any(), any(), any());
        verify(categoryRepository, never()).saveAllAndFlush(any());
    }

    @Test
    @DisplayName("deleteCategory: exclui a categoria quando não há tarefas vinculadas")
    void deleteCategory_noTasks_deletes() {

        Long id = 10L;
        Owner owner = Owner.create();
        Category category = new Category("Estudos", owner);

        when(categoryRepository.findByIdAndOwnerId(id, owner.getId())).thenReturn(Optional.of(category));
        when(taskRepository.existsByCategoryIdAndOwner(id, owner)).thenReturn(false);

        categoryService.deleteCategory(id, owner);

        verify(categoryRepository).delete(category);
    }


    @Test
    @DisplayName("deleteCategory: lança em uso e não exclui quando há tarefas vinculadas")
    void deleteCategory_withTasks_throwsAndDoesNotDelete() {
        Long id = 10L;
        Owner owner = Owner.create();
        Category category = new Category("Estudos", owner);

        when(categoryRepository.findByIdAndOwnerId(id, owner.getId())).thenReturn(Optional.of(category));
        when(taskRepository.existsByCategoryIdAndOwner(id, owner)).thenReturn(true);

        CategoryInUseException ex = assertThrows(CategoryInUseException.class,
                () -> categoryService.deleteCategory(id, owner));

        assertEquals("Category has tasks and cannot be deleted", ex.getMessage());
        verify(categoryRepository, never()).delete(any());
    }
}