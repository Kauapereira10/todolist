package br.com.kauapereira.todolist.service;

import br.com.kauapereira.todolist.dto.task.TaskRequestDTO;
import br.com.kauapereira.todolist.dto.task.TaskResponseDTO;
import br.com.kauapereira.todolist.model.Owner;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

@AllArgsConstructor
@Service
public class TaskCreationService {

    private final TaskService taskService;
    private final CategoryAssignmentService categoryAssignmentService;

    public TaskResponseDTO createTask(TaskRequestDTO dto, Owner owner) {
        TaskRequestDTO toSave = dto;
        if (dto.categoryId() == null) {
            Long categoryId = categoryAssignmentService.resolveCategoryId(dto.title(), dto.description(), owner);
            toSave = dto.withCategoryId(categoryId);
        }

        return taskService.createTask(toSave, owner);
    }

}
