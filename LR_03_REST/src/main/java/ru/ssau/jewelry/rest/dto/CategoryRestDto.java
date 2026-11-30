package ru.ssau.jewelry.rest.dto;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlRootElement;

@JacksonXmlRootElement(localName = "category")
public record CategoryRestDto(Long id, String name, String description) {
}
