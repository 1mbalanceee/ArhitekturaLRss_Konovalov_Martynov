package ru.ssau.jewelry.service;

import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import ru.ssau.jewelry.dto.CategoryForm;
import ru.ssau.jewelry.dto.CategoryViewDto;
import ru.ssau.jewelry.exception.BusinessException;
import ru.ssau.jewelry.exception.RecordNotFoundException;
import ru.ssau.jewelry.messaging.EntityChange;
import ru.ssau.jewelry.messaging.EntityChange.EntityType;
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
    private final ApplicationEventPublisher events;

    public CategoryService(CategoryRepository categories, ProductRepository products,
                           ApplicationEventPublisher events) {
        this.events = events;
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
        saveCategory(category, form.getName(), form.getDescription());
    }

    @Transactional
    public void delete(Long id, long version) {
        Category category = categories.findForChange(id).orElseThrow(CategoryService::missing);
        checkVersion(category.getVersion(), version);
        remove(category);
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
        return toRestDto(saveCategory(new Category(), request.getName(), request.getDescription()));
    }

    @Transactional
    public CategoryRestDto update(Long id, @Valid CategoryRestRequest request) {
        Category category = categories.findForChange(id).orElseThrow(CategoryService::missing);
        return toRestDto(saveCategory(category, request.getName(), request.getDescription()));
    }

    private Category saveCategory(Category category, String name, String description) {
        Long id = category.getId();
        if (categories.nameExists(name, id == null ? -1L : id)) {
            throw new BusinessException("name", "Категория с таким названием уже существует");
        }
        ObjectNode before = id == null ? null : EntityChange.snapshot(category);
        category.setName(name);
        category.setDescription(description == null || description.isBlank() ? null : description);
        if (id == null) {
            category = categories.save(category);
        }
        ObjectNode after = EntityChange.snapshot(category);
        if (!after.equals(before)) {
            events.publishEvent(EntityChange.of(EntityType.CATEGORY, category.getId(), before, after));
        }
        return category;
    }

    @Transactional
    public void deleteById(Long id) {
        Category category = categories.findForChange(id).orElseThrow(CategoryService::missing);
        remove(category);
    }

    private void remove(Category category) {
        if (products.existsByCategoryId(category.getId())) {
            throw new BusinessException("В категории есть изделия. Сначала удалите их или смените категорию");
        }
        ObjectNode before = EntityChange.snapshot(category);
        categories.delete(category);
        events.publishEvent(EntityChange.of(EntityType.CATEGORY, category.getId(), before, null));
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
