package ru.ssau.jewelry.rest.dto;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlRootElement;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@JacksonXmlRootElement(localName = "category")
public class CategoryRestRequest {
    @NotBlank(message = "Введите название категории")
    @Size(max = 100, message = "Название категории: не более 100 символов")
    private String name;

    @Size(max = 500, message = "Описание: не более 500 символов")
    private String description;

    public String getName() { return name; }
    public void setName(String name) { this.name = name == null ? null : name.trim(); }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description == null ? null : description.trim(); }
}
