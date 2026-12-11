package com.talha.invoicesnap.data;

import androidx.room.Embedded;

/** Query result: a product plus its current stock. */
public class ProductStock {
    @Embedded
    public Product product;
    public double stock;

    public boolean isLow() {
        return product != null && product.reorderLevel > 0 && stock <= product.reorderLevel;
    }
}
