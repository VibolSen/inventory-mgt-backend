package com.inventory.backend.service;

import com.inventory.backend.dto.CategoryDTO;
import com.inventory.backend.exception.InvalidOperationException;
import com.inventory.backend.exception.ResourceNotFoundException;
import com.inventory.backend.model.Category;
import com.inventory.backend.repository.CategoryRepository;
import com.inventory.backend.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public List<CategoryDTO> getAllCategories() {
        return categoryRepository.findAll().stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    public CategoryDTO getCategoryById(Long id) {
        Category category = findEntityById(id);
        return toDTO(category);
    }

    public Category findEntityById(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with ID: " + id));
    }

    @Transactional
    public CategoryDTO createCategory(CategoryDTO dto) {
        if (categoryRepository.existsByNameIgnoreCase(dto.getName())) {
            throw new InvalidOperationException("Category with name '" + dto.getName() + "' already exists.");
        }
        Category category = Category.builder()
                .name(dto.getName())
                .nameKm(dto.getNameKm() != null && !dto.getNameKm().trim().isEmpty() ? dto.getNameKm().trim() : null)
                .description(dto.getDescription())
                .descriptionKm(dto.getDescriptionKm())
                .build();
        return toDTO(categoryRepository.save(category));
    }

    @Transactional
    public CategoryDTO updateCategory(Long id, CategoryDTO dto) {
        Category category = findEntityById(id);
        if (!category.getName().equalsIgnoreCase(dto.getName()) && categoryRepository.existsByNameIgnoreCase(dto.getName())) {
            throw new InvalidOperationException("Category with name '" + dto.getName() + "' already exists.");
        }
        category.setName(dto.getName());
        category.setNameKm(dto.getNameKm() != null && !dto.getNameKm().trim().isEmpty() ? dto.getNameKm().trim() : null);
        category.setDescription(dto.getDescription());
        category.setDescriptionKm(dto.getDescriptionKm());
        return toDTO(categoryRepository.save(category));
    }

    @Transactional
    public void deleteCategory(Long id) {
        Category category = findEntityById(id);
        long productCount = productRepository.findByCategoryId(id).size();
        if (productCount > 0) {
            throw new InvalidOperationException("Cannot delete category with " + productCount + " associated products.");
        }
        categoryRepository.delete(category);
    }

    public CategoryDTO toDTO(Category category) {
        long count = productRepository.findByCategoryId(category.getId()).size();
        return CategoryDTO.builder()
                .id(category.getId())
                .name(category.getName())
                .nameKm(category.getNameKm())
                .description(category.getDescription())
                .descriptionKm(category.getDescriptionKm())
                .productCount(count)
                .createdAt(category.getCreatedAt())
                .updatedAt(category.getUpdatedAt())
                .build();
    }
}
