CREATE TABLE order_details
(
    id BIGSERIAL PRIMARY KEY ,
    order_id BIGINT NOT NULL,
    menu_item_id INTEGER,
    item_name TEXT NOT NULL ,
    unit_price NUMERIC(12, 2) NOT NULL ,
    quantity  INTEGER NOT NULL ,

    CONSTRAINT fk_order_details_order
        FOREIGN KEY (order_id)
        REFERENCES orders (id),

    CONSTRAINT fk_order_details_menu_item
        FOREIGN KEY (menu_item_id)
        REFERENCES menu_items (id)
        ON DELETE SET NULL,

    CONSTRAINT chk_order_details_price
        CHECK ( unit_price >= 0 ),

    CONSTRAINT chk_order_details_quantity
        CHECK ( quantity > 0 )
);
