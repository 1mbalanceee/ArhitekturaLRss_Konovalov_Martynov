package ru.ssau.jewelry.rest.dto;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlRootElement;

@JacksonXmlRootElement(localName = "error")
public record ApiErrorDto(int status, String message) {
}
