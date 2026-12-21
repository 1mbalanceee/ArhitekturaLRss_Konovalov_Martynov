<?xml version="1.0" encoding="UTF-8"?>
<xsl:stylesheet version="1.0" xmlns:xsl="http://www.w3.org/1999/XSL/Transform">
    <xsl:output method="html" encoding="UTF-8" indent="yes"/>

    <xsl:template match="/">
        <html lang="ru">
            <head>
                <meta charset="UTF-8"/>
                <meta name="viewport" content="width=device-width, initial-scale=1"/>
                <title>Ювелирный магазин - REST</title>
                <link rel="stylesheet" href="/css/style.css"/>
            </head>
            <body>
                <header>
                    <strong>Ювелирный магазин | REST</strong>
                    <nav aria-label="Навигация">
                        <a href="/api/products">Изделия</a>
                        <a href="/api/categories">Категории</a>
                        <a href="/products">Веб-интерфейс</a>
                        <a href="/audit">Журнал изменений</a>
                    </nav>
                </header>
                <main>
                    <xsl:apply-templates select="*"/>
                </main>
                <footer>Практическая работа №4 | Коновалов Павел, 6131 | Мартынов Олег, 6133</footer>
            </body>
        </html>
    </xsl:template>

    <xsl:template match="categories">
        <h1>Категории</h1>
        <xsl:choose>
            <xsl:when test="category">
                <div class="table-wrap">
                    <table>
                        <thead>
                            <tr>
                                <th>ID</th>
                                <th>Название</th>
                                <th>Описание</th>
                                <th>Изделия</th>
                            </tr>
                        </thead>
                        <tbody>
                            <xsl:for-each select="category">
                                <tr>
                                    <td><xsl:value-of select="id"/></td>
                                    <td><a href="/api/categories/{id}"><xsl:value-of select="name"/></a></td>
                                    <td><xsl:value-of select="description"/></td>
                                    <td><a href="/api/categories/{id}/products">Показать изделия</a></td>
                                </tr>
                            </xsl:for-each>
                        </tbody>
                    </table>
                </div>
            </xsl:when>
            <xsl:otherwise>
                <p>Категорий пока нет.</p>
            </xsl:otherwise>
        </xsl:choose>
    </xsl:template>

    <xsl:template match="category">
        <h1>Категория: <xsl:value-of select="name"/></h1>
        <dl>
            <dt>ID</dt><dd><xsl:value-of select="id"/></dd>
            <dt>Название</dt><dd><xsl:value-of select="name"/></dd>
            <dt>Описание</dt><dd><xsl:value-of select="description"/></dd>
        </dl>
        <p>
            <a href="/api/categories/{id}/products">Изделия этой категории</a>
            <xsl:text> | </xsl:text>
            <a href="/api/categories">Все категории</a>
        </p>
    </xsl:template>

    <xsl:template match="products">
        <h1>
            <xsl:choose>
                <xsl:when test="categoryName">
                    Изделия категории: <xsl:value-of select="categoryName"/>
                </xsl:when>
                <xsl:otherwise>Изделия</xsl:otherwise>
            </xsl:choose>
        </h1>
        <xsl:if test="categoryId">
            <p>
                <a href="/api/categories/{categoryId}">Карточка категории</a>
                <xsl:text> | </xsl:text>
                <a href="/api/products">Все изделия</a>
            </p>
        </xsl:if>
        <xsl:choose>
            <xsl:when test="product">
                <div class="table-wrap">
                    <table>
                        <thead>
                            <tr>
                                <th>ID</th>
                                <th>Артикул</th>
                                <th>Название</th>
                                <th>Категория</th>
                                <th>Металл</th>
                                <th>Проба</th>
                                <th>Вес, г</th>
                                <th>Цена</th>
                                <th>Остаток</th>
                            </tr>
                        </thead>
                        <tbody>
                            <xsl:for-each select="product">
                                <tr>
                                    <td><xsl:value-of select="id"/></td>
                                    <td><xsl:value-of select="sku"/></td>
                                    <td><a href="/api/products/{id}"><xsl:value-of select="name"/></a></td>
                                    <td><a href="/api/categories/{categoryId}"><xsl:value-of select="categoryName"/></a></td>
                                    <td><xsl:value-of select="metal"/></td>
                                    <td><xsl:value-of select="fineness"/></td>
                                    <td><xsl:value-of select="weightGrams"/></td>
                                    <td><xsl:value-of select="format-number(price, '0.00')"/></td>
                                    <td><xsl:value-of select="stock"/></td>
                                </tr>
                            </xsl:for-each>
                        </tbody>
                    </table>
                </div>
            </xsl:when>
            <xsl:otherwise>
                <p>Изделий пока нет.</p>
            </xsl:otherwise>
        </xsl:choose>
    </xsl:template>

    <xsl:template match="product">
        <h1>Изделие: <xsl:value-of select="name"/></h1>
        <dl>
            <dt>ID</dt><dd><xsl:value-of select="id"/></dd>
            <dt>Артикул</dt><dd><xsl:value-of select="sku"/></dd>
            <dt>Название</dt><dd><xsl:value-of select="name"/></dd>
            <dt>Категория</dt><dd><a href="/api/categories/{categoryId}"><xsl:value-of select="categoryName"/></a></dd>
            <dt>Металл</dt><dd><xsl:value-of select="metal"/></dd>
            <dt>Проба</dt><dd><xsl:value-of select="fineness"/></dd>
            <dt>Вес, г</dt><dd><xsl:value-of select="weightGrams"/></dd>
            <dt>Цена</dt><dd><xsl:value-of select="format-number(price, '0.00')"/></dd>
            <dt>Остаток</dt><dd><xsl:value-of select="stock"/></dd>
        </dl>
        <p>
            <a href="/api/products">Все изделия</a>
            <xsl:text> | </xsl:text>
            <a href="/api/categories/{categoryId}/products">Другие изделия категории</a>
        </p>
    </xsl:template>

    <xsl:template match="error">
        <h1>Ошибка <xsl:value-of select="status"/></h1>
        <p><xsl:value-of select="message"/></p>
        <p>
            <a href="/api/products">Изделия</a>
            <xsl:text> | </xsl:text>
            <a href="/api/categories">Категории</a>
        </p>
    </xsl:template>
</xsl:stylesheet>
