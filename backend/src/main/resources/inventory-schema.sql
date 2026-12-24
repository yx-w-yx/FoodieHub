ALTER TABLE menu_items
    ADD COLUMN stock INTEGER NOT NULL DEFAULT 100;

ALTER TABLE menu_items
    ADD CONSTRAINT chk_menu_items_stock
    CHECK ( stock >= 0 );