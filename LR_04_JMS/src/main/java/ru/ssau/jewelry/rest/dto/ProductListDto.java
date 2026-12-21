package ru.ssau.jewelry.rest.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlRootElement;
import java.util.List;

@JacksonXmlRootElement(localName = "products")
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProductListDto(
        Long categoryId,
        String categoryName,
        @JacksonXmlElementWrapper(useWrapping = false)
        @JacksonXmlProperty(localName = "product")
        List<ProductRestDto> items
) {
}
