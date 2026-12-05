CREATE TABLE aca_recipe (
    id UUID PRIMARY KEY,
    title VARCHAR(120) NOT NULL,
    kind VARCHAR(12) NOT NULL CHECK (kind IN ('PASTA','PIZZA','OTHER')),
    directions VARCHAR(2000) NOT NULL
);
CREATE TABLE aca_ingredient (
    recipe_id UUID NOT NULL REFERENCES aca_recipe(id),
    position INTEGER NOT NULL CHECK (position >= 0),
    ingredient VARCHAR(120) NOT NULL,
    PRIMARY KEY (recipe_id, position)
);
