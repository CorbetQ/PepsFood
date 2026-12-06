"""Petit catalogue déterministe suivant le contrat GET /v1/food/recipes."""

from urllib.parse import parse_qs

TITLE = "Crêpes du mercredi"
INGREDIENTS = ["250 g de farine", "20 cl de lait", "10 g de beurre"]
EXPECTED = [("farine", 250000, "g"), ("lait", 200000, "ml"), ("beurre", 10000, "g")]


def recipe(identifier, title, category, ingredients):
    return {
        "id": identifier,
        "title": title,
        "categories": [category],
        "ingredients": ingredients,
        "steps": ["Mélanger les ingrédients.", "Cuire à la poêle."],
        "minutes": 15,
        "servings": 4,
        "difficulty": "Facile",
        "source": "Cuisine de test",
        "author": "Agent de test",
        "url": "",
        "license": "",
    }


RECIPES = [
    recipe("crepes", TITLE, "Desserts", ["POUR LA PÂTE :", *INGREDIENTS]),
    recipe("galette", "Galette à la farine", "Plats", ["150 g de farine"]),
    recipe("poires", "Poires au four", "Desserts", ["2 poires"]),
]


def response(path, query, normalize):
    base = "/v1/food/recipes"
    if path == base + "/categories":
        return {
            "items": [
                {"category": "Desserts", "count": 2},
                {"category": "Plats", "count": 1},
            ],
            "total": 3,
        }
    if path != base:
        return next((r for r in RECIPES if path == base + "/" + r["id"]), None)
    params = parse_qs(query)
    term = normalize(params.get("q", [""])[0])
    category = params.get("category", [""])[0]
    matches = [
        r
        for r in RECIPES
        if term in normalize(" ".join([r["title"], *r["ingredients"]]))
        and (not category or category in r["categories"])
    ]
    return {
        "items": [
            {
                k: r[k]
                for k in (
                    "id",
                    "title",
                    "minutes",
                    "categories",
                    "source",
                    "license",
                    "url",
                )
            }
            for r in matches
        ],
        "nextOffset": None,
    }
