package ru.ssau.jewelry.service;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import ru.ssau.jewelry.dto.CategoryForm;
import ru.ssau.jewelry.dto.CategoryViewDto;
import ru.ssau.jewelry.exception.BusinessException;
import ru.ssau.jewelry.exception.RecordNotFoundException;
import ru.ssau.jewelry.model.Category;
import ru.ssau.jewelry.repository.CategoryRepository;
import ru.ssau.jewelry.repository.ProductRepository;
import ru.ssau.jewelry.rest.dto.CategoryRestDto;
import ru.ssau.jewelry.rest.dto.CategoryRestRequest;

@Service
@Validated
@Transactional(readOnly = true)
public class CategoryService {
    private final CategoryRepository categories;
    private final ProductRepository products;

    public CategoryService(CategoryRepository categories, ProductRepository products) {
        this.categories = categories;
        this.products = products;
    }

    public List<CategoryViewDto> findAll() {
        return categories.findAllByOrderByNameAsc().stream()
                .map(c -> new CategoryViewDto(c.getId(), c.getVersion(), c.getName(), c.getDescription()))
                .toList();
    }

    public CategoryForm findForm(Long id) {
        Category category = categories.findById(id).orElseThrow(CategoryService::missing);
        CategoryForm form = new CategoryForm();
        form.setId(category.getId());
        form.setVersion(category.getVersion());
        form.setName(category.getName());
        form.setDescription(category.getDescription());
        return form;
    }

    @Transactional
    public void save(@Valid CategoryForm form) {
        Category category = form.getId() == null ? new Category()
                : categories.findForChange(form.getId()).orElseThrow(CategoryService::missing);
        if (form.getId() != null) {
            checkVersion(category.getVersion(), form.getVersion());
        }
        if (categories.nameExists(form.getName(), form.getId() == null ? -1L : form.getId())) {
            throw new BusinessException("name", "Категория с таким названием уже существует");
        }
        category.setName(form.getName());
        category.setDescription(form.getDescription());
        if (form.getId() == null) {
            categories.save(category);
        }
    }

    @Transactional
    public void delete(Long id, long version) {
        Category category = categories.findForChange(id).orElseThrow(CategoryService::missing);
        checkVersion(category.getVersion(), version);
        if (products.existsByCategoryId(id)) {
            throw new BusinessException("В категории есть изделия. Сначала удалите их или смените категорию");
        }
        categories.delete(category);
    }

    public List<CategoryRestDto> findAllForRest() {
        return categories.findAllByOrderByNameAsc().stream()
                .map(CategoryService::toRestDto)
                .toList();
    }

    public CategoryRestDto findById(Long id) {
        Category category = categories.findById(id).orElseThrow(CategoryService::missing);
        return toRestDto(category);
    }

    @Transactional
    public CategoryRestDto create(@Valid CategoryRestRequest request) {
        if (categories.nameExists(request.getName(), -1L)) {
            throw new BusinessException("name", "Категория с таким названием уже существует");
        }
        Category category = new Category();
        category.setName(request.getName());
        category.setDescription(request.getDescription());
        Category saved = categories.save(category);
        return toRestDto(saved);
    }

    @Transactional
    public CategoryRestDto update(Long id, @Valid CategoryRestRequest request) {
        Category category = categories.findForChange(id).orElseThrow(CategoryService::missing);
        if (categories.nameExists(request.getName(), id)) {
            throw new BusinessException("name", "Категория с таким названием уже существует");
        }
        category.setName(request.getName());
        category.setDescription(request.getDescription());
        return toRestDto(category);
    }

    @Transactional
    public void deleteById(Long id) {
        Category category = categories.findForChange(id).orElseThrow(CategoryService::missing);
        if (products.existsByCategoryId(id)) {
            throw new BusinessException("В категории есть изделия. Сначала удалите их или смените категорию");
        }
        categories.delete(category);
    }

    private static CategoryRestDto toRestDto(Category category) {
        return new CategoryRestDto(category.getId(), category.getName(), category.getDescription());
    }

    private static RecordNotFoundException missing() {
        return new RecordNotFoundException("Категория не найдена или уже удалена. Обновите страницу");
    }

    private static void checkVersion(long actual, Long expected) {
        if (expected == null || actual != expected) {
            throw new BusinessException("Данные изменены в другой вкладке. Обновите страницу и повторите действие");
        }
    }
}
