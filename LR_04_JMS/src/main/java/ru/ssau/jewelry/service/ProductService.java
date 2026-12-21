package ru.ssau.jewelry.service;

import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import ru.ssau.jewelry.dto.ProductForm;
import ru.ssau.jewelry.dto.ProductInput;
import ru.ssau.jewelry.dto.ProductViewDto;
import ru.ssau.jewelry.exception.BusinessException;
import ru.ssau.jewelry.exception.RecordNotFoundException;
import ru.ssau.jewelry.messaging.EntityChange;
import ru.ssau.jewelry.messaging.EntityChange.EntityType;
import ru.ssau.jewelry.model.Category;
import ru.ssau.jewelry.model.Product;
import ru.ssau.jewelry.repository.CategoryRepository;
import ru.ssau.jewelry.repository.ProductRepository;
import ru.ssau.jewelry.rest.dto.ProductRestDto;
import ru.ssau.jewelry.rest.dto.ProductRestRequest;

@Service
@Validated
@Transactional(readOnly = true)
public class ProductService {
    private final ProductRepository products;
    private final CategoryRepository categories;
    private final ApplicationEventPublisher events;

    public ProductService(ProductRepository products, CategoryRepository categories,
                          ApplicationEventPublisher events) {
        this.events = events;
        this.products = products;
        this.categories = categories;
    }

    public List<ProductViewDto> findAll() {
        return products.findAllByOrderByIdDesc().stream()
                .map(p -> new ProductViewDto(p.getId(), p.getVersion(), p.getSku(), p.getName(),
                        p.getCategory().getName(), p.getMetal(), p.getFineness(), p.getWeightGrams(),
                        p.getPrice(), p.getStock()))
                .toList();
    }

    public ProductForm findForm(Long id) {
        Product product = products.findById(id).orElseThrow(ProductService::missing);
        ProductForm form = new ProductForm();
        form.setId(product.getId());
        form.setVersion(product.getVersion());
        form.setSku(product.getSku());
        form.setName(product.getName());
        form.setMetal(product.getMetal());
        form.setFineness(product.getFineness());
        form.setWeightGrams(product.getWeightGrams());
        form.setPrice(product.getPrice());
        form.setStock(product.getStock());
        form.setCategoryId(product.getCategory().getId());
        return form;
    }

    @Transactional
    public void save(@Valid ProductForm form) {
        Product product = form.getId() == null ? new Product()
                : products.findForChange(form.getId()).orElseThrow(ProductService::missing);
        if (form.getId() != null) {
            checkVersion(product.getVersion(), form.getVersion());
        }
        saveProduct(product, form, "Выбранная категория не существует. Выберите другую");
    }

    @Transactional
    public void delete(Long id, long version) {
        Product product = products.findForChange(id).orElseThrow(ProductService::missing);
        checkVersion(product.getVersion(), version);
        remove(product);
    }

    public List<ProductRestDto> findAllForRest() {
        return products.findAllByOrderByIdDesc().stream()
                .map(ProductService::toRestDto)
                .toList();
    }

    public List<ProductRestDto> findByCategoryForRest(Long categoryId) {
        if (!categories.existsById(categoryId)) {
            throw new RecordNotFoundException("Категория не найдена");
        }
        return products.findAllByCategoryIdOrderByIdDesc(categoryId).stream()
                .map(ProductService::toRestDto)
                .toList();
    }

    public ProductRestDto findById(Long id) {
        Product product = products.findById(id).orElseThrow(ProductService::missing);
        return toRestDto(product);
    }

    @Transactional
    public ProductRestDto create(@Valid ProductRestRequest request) {
        return toRestDto(saveProduct(new Product(), request, "Выбранная категория не существует"));
    }

    @Transactional
    public ProductRestDto update(Long id, @Valid ProductRestRequest request) {
        Product product = products.findForChange(id).orElseThrow(ProductService::missing);
        return toRestDto(saveProduct(product, request, "Выбранная категория не существует"));
    }

    private Product saveProduct(Product product, ProductInput input, String categoryError) {
        Long id = product.getId();
        Category category = categories.findById(input.getCategoryId()).orElseThrow(() ->
                new BusinessException("categoryId", categoryError));
        if (products.existsBySkuAndIdNot(input.getSku(), id == null ? -1L : id)) {
            throw new BusinessException("sku", "Изделие с таким артикулом уже существует");
        }

        ObjectNode before = id == null ? null : EntityChange.snapshot(product);
        product.setSku(input.getSku());
        product.setName(input.getName());
        product.setMetal(input.getMetal());
        product.setFineness(input.getFineness());
        product.setWeightGrams(input.getWeightGrams());
        product.setPrice(input.getPrice());
        product.setStock(input.getStock());
        product.setCategory(category);

        if (id == null) {
            product = products.save(product);
        }
        ObjectNode after = EntityChange.snapshot(product);
        if (!after.equals(before)) {
            events.publishEvent(EntityChange.of(EntityType.PRODUCT, product.getId(), before, after));
        }
        return product;
    }

    @Transactional
    public void deleteById(Long id) {
        Product product = products.findForChange(id).orElseThrow(ProductService::missing);
        remove(product);
    }

    private void remove(Product product) {
        ObjectNode before = EntityChange.snapshot(product);
        products.delete(product);
        events.publishEvent(EntityChange.of(EntityType.PRODUCT, product.getId(), before, null));
    }

    private static ProductRestDto toRestDto(Product p) {
        return new ProductRestDto(
                p.getId(), p.getSku(), p.getName(),
                p.getCategory().getId(), p.getCategory().getName(),
                p.getMetal(), p.getFineness(), p.getWeightGrams(), p.getPrice(), p.getStock()
        );
    }

    private static RecordNotFoundException missing() {
        return new RecordNotFoundException("Изделие не найдено или уже удалено. Обновите страницу");
    }

    private static void checkVersion(long actual, Long expected) {
        if (expected == null || actual != expected) {
            throw new BusinessException("Данные изменены в другой вкладке. Обновите страницу и повторите действие");
        }
    }
}
