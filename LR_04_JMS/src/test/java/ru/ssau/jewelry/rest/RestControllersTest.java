package ru.ssau.jewelry.rest;

import java.io.InputStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.util.List;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.ssau.jewelry.exception.RecordNotFoundException;
import ru.ssau.jewelry.rest.dto.CategoryRestDto;
import ru.ssau.jewelry.rest.dto.ProductRestDto;
import ru.ssau.jewelry.service.CategoryService;
import ru.ssau.jewelry.service.ProductService;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({CategoryRestController.class, ProductRestController.class, RestExceptionHandler.class})
@Import(XmlStylesheetConfig.class)
class RestControllersTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    CategoryService categoryService;

    @MockitoBean
    ProductService productService;

    @Test
    void categoriesReturnJsonAndXmlWithStylesheet() throws Exception {
        CategoryRestDto rings = new CategoryRestDto(1L, "Кольца", "Золотые и серебряные кольца");
        when(categoryService.findAllForRest()).thenReturn(List.of(rings));

        mvc.perform(get("/api/categories").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.items[0].name").value("Кольца"));

        String xml = mvc.perform(get("/api/categories").accept(MediaType.APPLICATION_XML))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andExpect(content().string(containsString("<?xml-stylesheet type=\"text/xsl\" href=\"/xsl/catalog.xsl\"?>")))
                .andExpect(content().string(containsString("<categories>")))
                .andReturn().getResponse().getContentAsString();

        String html = applyXsl(xml);
        assertTrue(html.contains("Кольца"));
        assertTrue(html.contains("/api/categories/1/products"));
    }

    @Test
    void browserAcceptHeaderReceivesXmlWithStylesheetAndRendersHtml() throws Exception {
        ProductRestDto ring = new ProductRestDto(
                10L, "RNG-001", "Кольцо классическое", 1L, "Кольца",
                "Золото", 585, new BigDecimal("3.250"), new BigDecimal("25900.00"), 4
        );
        when(productService.findAllForRest()).thenReturn(List.of(ring));

        String xml = mvc.perform(get("/api/products")
                        .accept("text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andExpect(content().string(containsString("<?xml-stylesheet type=\"text/xsl\" href=\"/xsl/catalog.xsl\"?>")))
                .andReturn().getResponse().getContentAsString();

        String html = applyXsl(xml);
        assertTrue(html.contains("Кольцо классическое"));
        assertTrue(html.contains("/api/products/10"));
        assertTrue(html.contains("/api/categories/1"));
    }

    @Test
    void createAndUpdateCategoryWorkWithJsonAndXml() throws Exception {
        CategoryRestDto created = new CategoryRestDto(2L, "Серьги", "Серьги с камнями");
        when(categoryService.create(any())).thenReturn(created);

        mvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Серьги\",\"description\":\"Серьги с камнями\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/categories/2")))
                .andExpect(jsonPath("$.id").value(2));

        CategoryRestDto updated = new CategoryRestDto(2L, "Серьги золотые", "Обновлено");
        when(categoryService.update(eq(2L), any())).thenReturn(updated);

        mvc.perform(put("/api/categories/2")
                        .contentType(MediaType.APPLICATION_XML)
                        .accept(MediaType.APPLICATION_XML)
                        .content("<category><name>Серьги золотые</name><description>Обновлено</description></category>"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<?xml-stylesheet type=\"text/xsl\" href=\"/xsl/catalog.xsl\"?>")))
                .andExpect(content().string(containsString("<name>Серьги золотые</name>")));
    }

    @Test
    void createProductWithXmlAndDeleteReturnExpectedStatuses() throws Exception {
        ProductRestDto created = new ProductRestDto(
                11L, "BRC-01", "Браслет", 1L, "Кольца",
                "Серебро", 925, new BigDecimal("10.500"), new BigDecimal("8500.00"), 3
        );
        when(productService.create(any())).thenReturn(created);

        String body = """
                <product>
                    <sku>BRC-01</sku>
                    <name>Браслет</name>
                    <metal>Серебро</metal>
                    <fineness>925</fineness>
                    <weightGrams>10.500</weightGrams>
                    <price>8500.00</price>
                    <stock>3</stock>
                    <categoryId>1</categoryId>
                </product>
                """;

        mvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_XML)
                        .accept(MediaType.APPLICATION_XML)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/products/11")))
                .andExpect(content().string(containsString("<sku>BRC-01</sku>")));

        mvc.perform(delete("/api/products/11"))
                .andExpect(status().isNoContent());
        verify(productService).deleteById(11L);
    }

    @Test
    void missingEntityReturns404InJsonAndXml() throws Exception {
        when(productService.findById(999L)).thenThrow(new RecordNotFoundException("Изделие не найдено"));

        mvc.perform(get("/api/products/999").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        String xml = mvc.perform(get("/api/products/999").accept(MediaType.APPLICATION_XML))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("<?xml-stylesheet type=\"text/xsl\" href=\"/xsl/catalog.xsl\"?>")))
                .andExpect(content().string(containsString("<error>")))
                .andReturn().getResponse().getContentAsString();

        String html = applyXsl(xml);
        assertTrue(html.contains("Ошибка 404"));
        assertTrue(html.contains("Изделие не найдено"));
    }

    private static String applyXsl(String xml) throws Exception {
        try (InputStream xsl = RestControllersTest.class.getResourceAsStream("/static/xsl/catalog.xsl")) {
            Transformer transformer = TransformerFactory.newDefaultInstance().newTransformer(new StreamSource(xsl));
            StringWriter writer = new StringWriter();
            transformer.transform(new StreamSource(new StringReader(xml)), new StreamResult(writer));
            return writer.toString();
        }
    }
}
