package ru.ssau.jewelry.rest.dto;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlRootElement;
import java.math.BigDecimal;

@JacksonXmlRootElement(localName = "product")
public record ProductRestDto(
        Long id,
        String sku,
        String name,
        Long categoryId,
        String categoryName,
        String metal,
        Integer fineness,
        BigDecimal weightGrams,
        BigDecimal price,
        Integer stock
) {
}
