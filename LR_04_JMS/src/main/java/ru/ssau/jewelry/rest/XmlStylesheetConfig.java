package ru.ssau.jewelry.rest;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpOutputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.xml.MappingJackson2XmlHttpMessageConverter;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class XmlStylesheetConfig implements WebMvcConfigurer {
    private static final byte[] XML_HEADER = (
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                    + "<?xml-stylesheet type=\"text/xsl\" href=\"/xsl/catalog.xsl\"?>\n"
    ).getBytes(StandardCharsets.UTF_8);

    @Override
    public void extendMessageConverters(List<HttpMessageConverter<?>> converters) {
        for (int i = 0; i < converters.size(); i++) {
            if (converters.get(i) instanceof MappingJackson2XmlHttpMessageConverter xmlConverter) {
                converters.set(i, new StylesheetXmlConverter(xmlConverter.getObjectMapper()));
                return;
            }
        }
    }

    private static final class StylesheetXmlConverter extends MappingJackson2XmlHttpMessageConverter {
        StylesheetXmlConverter(ObjectMapper objectMapper) {
            super(objectMapper);
        }

        @Override
        protected void writeInternal(Object object, Type type, HttpOutputMessage outputMessage) throws IOException {
            outputMessage.getBody().write(XML_HEADER);
            super.writeInternal(object, type, outputMessage);
        }
    }
}
