#!/usr/bin/env python3
"""Teste des objectifs d’utilisabilité sur le vrai client PepsFood web."""

import argparse
import hashlib
from collections import Counter
from datetime import datetime, timezone
from urllib.request import build_opener, ProxyHandler
from urllib.error import HTTPError
from dataclasses import asdict, dataclass
import json
from pathlib import Path
import re
import subprocess
import sys
import time
import unicodedata
from urllib.parse import parse_qs, urlparse

import catalog_fixture as catalog
from personas import profiles as generate_profiles

from playwright.sync_api import Error as BrowserError, sync_playwright


@dataclass(frozen=True)
class Context:
    name: str
    width: int
    height: int
    input: str
    need: str
    query: str
    product: str
    category: str
    familiar: bool = False
    wish: str = ""
    dark: bool = False
    text_scale: float = 1.0
    reduce_motion: bool = False


CONTEXTS = [
    Context(
        "tactile-compact",
        360,
        740,
        "touch",
        "Première utilisation, saisie rapide avec une faute.",
        "courgete",
        "Courgette",
        "Légumes",
    ),
    Context(
        "tactile-nuit",
        390,
        844,
        "touch",
        "Inventaire habituel, utilisation en soirée.",
        "spaghetti",
        "Pâtes",
        "Féculents et légumineuses",
        familiar=True,
        dark=True,
    ),
    Context(
        "lecture-agrandie",
        390,
        844,
        "touch",
        "Texte agrandi et recherche par début de mot.",
        "carot",
        "Carotte",
        "Légumes",
        text_scale=1.5,
    ),
    Context(
        "clavier-bureau",
        1280,
        800,
        "keyboard",
        "Navigation par tabulation, saisie d’un mot sans accent.",
        "epinard",
        "Épinard",
        "Légumes",
        familiar=True,
    ),
    Context(
        "tablette-tactile",
        820,
        1180,
        "touch",
        "Planification en cuisine, demande de salade, recherche au pluriel.",
        "tomates",
        "Tomate",
        "Légumes",
        wish="salade",
    ),
    Context(
        "souris-mouvements-reduits",
        1024,
        768,
        "mouse",
        "Consultation sur ordinateur, envie de soupe, saisie sans ligature.",
        "oeuf",
        "Œuf",
        "Produits laitiers et œufs",
        wish="soupe",
        familiar=True,
        reduce_motion=True,
    ),
    Context(
        "telephone-paysage",
        740,
        360,
        "touch",
        "Téléphone tenu en paysage, recherche d’un fruit au pluriel.",
        "bananes",
        "Banane",
        "Fruits",
        familiar=True,
    ),
    Context(
        "clavier-agrandi",
        800,
        640,
        "keyboard",
        "Navigation par tabulation sur bureau compact, texte à 125 %.",
        "poivron",
        "Poivron",
        "Légumes",
        text_scale=1.25,
        reduce_motion=True,
    ),
    Context(
        "petit-ordinateur",
        960,
        600,
        "mouse",
        "Petit écran de cuisine, recherche par synonyme.",
        "laitue",
        "Salade verte",
        "Légumes",
    ),
    Context(
        "tablette-soir",
        768,
        1024,
        "touch",
        "Planification du repas sur tablette en mode sombre, gros caractères.",
        "fraises",
        "Fraise",
        "Fruits",
        dark=True,
        text_scale=1.25,
        wish="soupe",
    ),
]
GOALS = ("produit", "recette", "annuler", "stock-vide", "catalogue")
LIMITS = {"produit": 7, "recette": 7, "annuler": 6, "stock-vide": 3}
HOUSE = "/v1/food/households/2c468ba2-7604-4bd3-8571-d18c04a07de1"


class Blocked(Exception):
    """Objectif impossible avec les libellés accessibles au profil."""


def norm(text):
    return "".join(
        ch
        for ch in unicodedata.normalize("NFKD", text.lower())
        if not unicodedata.combining(ch)
    ).strip()


class Book:
    def __init__(self, process, stock):
        self.process = process
        self.actions = []
        self.catalog_queries = []
        self.version = 0
        self.value = self.reduce(None)
        if stock:
            for name in ("Courgette", "Tomate", "Riz"):
                self.value = self.reduce(
                    {
                        "type": "purchase",
                        "line": {
                            "name": name,
                            "quantity": 500000,
                            "unit": "g",
                            "location": "Cuisine",
                            "expiry": "inconnue",
                            "date": None,
                            "price": None,
                            "gtin": None,
                        },
                    }
                )

    def reduce(self, action):
        self.process.stdin.write(
            json.dumps({"book": getattr(self, "value", None), "action": action}) + "\n"
        )
        self.process.stdin.flush()
        result = json.loads(self.process.stdout.readline())
        if "error" in result:
            raise ValueError(result["error"])
        return result["result"]

    def snapshot(self):
        return {"id": HOUSE.split("/")[-1], "version": self.version, "book": self.value}

    def respond(self, route, web_url):
        req = route.request
        url = urlparse(req.url)
        path = url.path
        if not path.startswith("/v1/") and url.netloc == urlparse(web_url).netloc:
            route.continue_()
            return
        if path == "/v1/food/status":
            data = {
                "schemaVersion": 1,
                "enabled": True,
                "ai": False,
                "sso": {"web": False},
            }
        elif path.startswith("/v1/food/recipes") and req.method == "GET":
            data = catalog.response(path, url.query, norm)
            if path == "/v1/food/recipes":
                self.catalog_queries.append(url.query)
            if data is None:
                route.fulfill(status=404, json={"message": "Recette introuvable."})
                return
        elif path == "/v1/food/households":
            data = {
                "items": [
                    {
                        "id": self.snapshot()["id"],
                        "accepted": True,
                        "personal": True,
                        "role": "owner",
                    }
                ]
            }
        elif path == HOUSE:
            data = self.snapshot()
        elif path == HOUSE + "/mutations" and req.method == "POST":
            try:
                self.value = self.reduce(req.post_data_json["action"])
            except (ValueError, KeyError) as error:
                route.fulfill(status=400, json={"message": str(error)})
                return
            self.actions.append(req.post_data_json["action"]["type"])
            self.version += 1
            data = self.snapshot()
        else:
            route.abort()
            return
        route.fulfill(json=data)


class Journey:
    def __init__(self, page, profile, book):
        self.page, self.profile, self.book = page, profile, book
        self.trace, self.friction = [], []

    def focus(self, el):
        if self.profile.input != "keyboard":
            return
        limit = (
            self.page.locator(
                "a[href],button,input,summary,select,textarea,[tabindex]"
            ).count()
            + 2
        )
        for tabs in range(limit):
            if el.evaluate("e => e === document.activeElement"):
                self.trace.append({"tabulations": tabs})
                return
            self.page.keyboard.press("Tab")
        raise Blocked("Contrôle inaccessible par la touche Tab.")

    def click(self, el, step, checkbox=False):
        self.focus(el)
        hit = (
            el.locator("..")
            if checkbox and el.evaluate("e => e.parentElement.tagName === 'LABEL'")
            else el
        )
        rect = hit.bounding_box()
        if (
            self.profile.input == "touch"
            and rect
            and min(rect["width"], rect["height"]) < 44
        ):
            self.friction.append(f"{step} : cible tactile de moins de 44 pixels CSS")
        self.trace.append({"action": "activer", "cible": step})
        if self.profile.input == "keyboard":
            self.page.keyboard.press("Space" if checkbox else "Enter")
        elif self.profile.input == "touch":
            hit.tap()
        else:
            hit.click()

    def control(self, patterns, required=True):
        # Nom accessible pour les boutons, texte de résumé pour les blocs dépliables.
        for pattern in patterns:
            rx = re.compile(pattern, re.I)
            for loc in (
                self.page.get_by_role("button", name=rx),
                self.page.get_by_role("option", name=rx),
                self.page.locator("summary").filter(has_text=rx),
            ):
                matches = [el for el in loc.all() if el.is_visible()]
                if len(matches) == 1:
                    return matches[0]
                if len(matches) > 1:
                    raise Blocked(
                        f"Choix ambigu, {len(matches)} commandes correspondent à « {pattern} »."
                    )
        if required:
            raise Blocked(
                "Aucune commande visible correspondant à " + ", ".join(patterns)
            )
        return None

    def button(self, patterns, required=True):
        target = self.control(patterns, required)
        if target is not None:
            self.click(target, target.inner_text().strip()[:90])
        return target is not None

    def field(self, pattern):
        loc = self.page.get_by_role("textbox", name=re.compile(pattern, re.I))
        matches = [e for e in loc.all() if e.is_visible()]
        return matches[0] if len(matches) == 1 else None

    def type(self, el, text):
        self.focus(el)
        self.trace.append({"action": "saisir", "texte": text})
        if self.profile.input == "keyboard":
            self.page.keyboard.press("Control+a")
            self.page.keyboard.insert_text(text)
        else:
            el.fill(text)

    def product(self):
        self.button(
            [r"^Stocks$"]
            if self.profile.familiar
            else [r"^Mon garde-manger", r"^Stocks$"]
        )
        if self.field(r"^Produit") is None:
            self.button([r"^Ajouter un produit", r"^Ajouter un lot"])
        product = self.field(r"^Produit")
        if product is None:
            raise Blocked("Aucun champ de nom de produit identifiable.")
        self.type(product, self.profile.query)
        match = "^" + re.escape(self.profile.product) + r"\b"
        self.wait(
            lambda: self.control([match], False) is not None,
            f"La recherche « {self.profile.query} » ne présente pas {self.profile.product} comme choix.",
        )
        self.button([match])
        self.button([r"^Ajouter au stock", r"^Confirmer l.achat"])
        self.wait(
            lambda: bool(self.book.value["lots"]),
            "Ajout non confirmé dans le foyer simulé.",
        )
        lot = self.book.value["lots"][-1]
        if (
            norm(lot["name"]) != norm(self.profile.product)
            or lot.get("category") != self.profile.category
        ):
            raise Blocked(
                "Le lot enregistré doit conserver le nom corrigé et sa catégorie."
            )
        self.facts.update(produit=lot["name"], categorie=lot["category"])

    def recipe(self, cancel):
        self.button([r"^Recettes$"])
        if self.profile.wish:
            wish = self.field(r"^Envie ou plat")
            if wish is None:
                raise Blocked("Champ pour préciser une envie introuvable.")
            self.type(wish, self.profile.wish)
        self.button([r"^Proposer une recette"])
        if self.book.actions:
            raise Blocked("La proposition a déjà modifié le foyer.")
        self.wait(
            lambda: self.control([r"^Enregistrer la recette"], False) is not None,
            "Brouillon de recette introuvable.",
        )
        if cancel:
            self.button([r"^Annuler", r"^Abandonner", r"^Fermer le brouillon"])
            if self.book.actions or self.control([r"^Enregistrer la recette"], False):
                raise Blocked("L’abandon doit fermer la proposition sans écriture.")
            return
        title = self.field(r"^(Nom|Titre).*recette")
        if title is None:
            raise Blocked("Le nom du brouillon ne peut pas être modifié.")
        self.type(title, "Dîner du foyer")
        self.button([r"^Enregistrer la recette"])
        self.wait(
            lambda: bool(self.book.value["recipes"]),
            "La recette n’a pas été enregistrée.",
        )
        recipe = self.book.value["recipes"][-1]
        if recipe["name"] != "Dîner du foyer" or not recipe["ingredients"]:
            raise Blocked(
                "Le brouillon modifié ou ses ingrédients n’ont pas été conservés."
            )

    def empty_stock(self):
        self.button([r"^Recettes$"])
        proposal = self.control([r"^Proposer une recette"], False)
        if proposal and proposal.is_enabled():
            self.click(proposal, "Proposer une recette")
        msg = self.page.locator("main").inner_text()
        if not re.search(
            r"(ajout\w*|enregistr\w*|manque|vide|besoin|aucun).{0,55}(produit|stock|ingrédient|lot)|(stock|ingrédient).{0,30}vide",
            msg,
            re.I | re.S,
        ):
            raise Blocked("Le stock vide ne présente pas d’explication actionnable.")
        if self.book.actions:
            raise Blocked("Le parcours sans stock a modifié le foyer.")
        shortcut = self.control(
            [
                r"^Ajouter (un|mon premier) produit",
                r"^(Ouvrir|Voir).*(garde-manger|stocks)",
            ],
            False,
        )
        if shortcut is None:
            self.friction.append(
                "Stock vide : aucun raccourci direct pour démarrer le stock."
            )
        else:
            self.click(shortcut, shortcut.inner_text())
            self.page.get_by_role(
                "heading", name=re.compile("stocks|garde-manger", re.I)
            ).first.wait_for()

    def catalogue(self, goal):
        before = list(self.book.actions)
        search = self.page.get_by_role("searchbox", name="Nom ou ingrédient")
        if goal == "annuler":
            self.button([r"^Parcourir le catalogue$"])
            if self.profile.input == "keyboard":
                self.wait(
                    lambda: search.is_visible()
                    and search.evaluate("e => e === document.activeElement"),
                    "Après l’abandon, le raccourci doit placer le focus sur la recherche.",
                )
        else:
            if self.control([r"^Catalogue de recettes$"], False) is None:
                self.button([r"^Recettes$"])
            self.button([r"^Catalogue de recettes$"])
        category = self.page.get_by_role("combobox", name="Catégorie", exact=True)
        target_category = "Desserts"
        self.wait(
            lambda: target_category in category.locator("option").all_text_contents(),
            "Catégories indisponibles.",
        )
        if goal == "stock-vide":
            self.type(search, "zzzzzz")
            self.button([r"^Rechercher$"])
            self.page.get_by_text(re.compile("^Aucune recette trouvée")).wait_for()
        term = "crepes" if goal == "recette" else "farine"
        self.type(search, term)
        self.focus(category)
        self.trace.append({"action": "sélectionner", "catégorie": target_category})
        if self.profile.input == "keyboard":
            self.page.keyboard.press("Home")
            self.page.keyboard.press("d")
        else:
            category.select_option(label=target_category)
        self.button([r"^Rechercher$"])
        self.wait(
            lambda: self.book.catalog_queries
            and parse_qs(self.book.catalog_queries[-1]).get("category")
            == [target_category]
            and parse_qs(self.book.catalog_queries[-1]).get("q") == [term],
            "La recherche et la catégorie n’ont pas été transmises ensemble.",
        )
        self.wait(
            lambda: self.page.get_by_text("Recettes 1 à 1", exact=True).is_visible(),
            "Résultat filtré introuvable.",
        )
        title = ["^" + re.escape(catalog.TITLE) + "$"]
        self.button(title)
        boxes = [
            self.page.get_by_role("checkbox", name=line, exact=True)
            for line in catalog.INGREDIENTS
        ]
        boxes[0].wait_for()
        if goal == "annuler":
            self.click(boxes[0], catalog.INGREDIENTS[0], checkbox=True)
            if self.profile.name == "clavier-bureau":
                self.trace.append({"action": "raccourci", "touche": "Échap"})
                self.page.keyboard.press("Escape")
            else:
                self.button([r"^Choisir une autre recette$"])
            if self.profile.input == "keyboard":
                self.wait(
                    lambda: self.control(title, False) is not None
                    and self.control(title).evaluate(
                        "e => e === document.activeElement"
                    ),
                    "Le retour ne redonne pas le focus au titre choisi.",
                )
            self.button(title)
            boxes[0].wait_for()
        if not all(box.is_checked() for box in boxes):
            raise Blocked("La fiche ne propose pas tous les ingrédients au départ.")
        if goal in ("catalogue", "stock-vide"):
            self.button([r"^Tout désélectionner$"])
            if self.control([r"^Ajouter à ma liste de courses$"]).is_enabled():
                raise Blocked("Une liste vide peut être envoyée.")
            selected = [0] if goal == "stock-vide" else [0, 2]
            toggles = selected
        else:
            selected = [0, 1]
            toggles = [2]
        for i in toggles:
            self.click(boxes[i], catalog.INGREDIENTS[i], checkbox=True)
        if self.book.actions != before:
            raise Blocked("L’exploration a modifié le foyer avant confirmation.")
        self.button([r"^Ajouter à ma liste de courses$"])
        self.wait(
            lambda: self.control([r"^Voir ma liste de courses$"], False) is not None,
            "Aucune confirmation d’ajout.",
        )
        self.button([r"^Voir ma liste de courses$"])
        self.page.get_by_role(
            "heading", name=re.compile("courses", re.I)
        ).first.wait_for()
        expected = [catalog.EXPECTED[i] for i in selected]
        items = self.book.value["items"]
        actual = [
            (i["name"], i["quantity"], i["unit"])
            for i in items
            if i["list"] == "Courses"
        ]
        if Counter(actual) != Counter(expected) or self.book.actions[len(before) :] != [
            "item"
        ] * len(expected):
            raise Blocked("Les courses enregistrées diffèrent de la sélection.")
        screen = norm(self.page.locator("main").inner_text())
        if any(norm(name) not in screen for name, _, _ in expected):
            raise Blocked("Un ingrédient enregistré manque sur l’écran Courses.")
        self.facts.update(
            recherche=term,
            catégorie_catalogue=target_category,
            recette_catalogue=catalog.TITLE,
            courses=expected,
        )

    def wait(self, test, complaint):
        until = time.monotonic() + 2
        while not test():
            if time.monotonic() >= until:
                raise Blocked(complaint)
            self.page.wait_for_timeout(80)

    def run(self, goal):
        self.facts = {}
        if goal == "produit":
            self.product()
        elif goal == "stock-vide":
            self.empty_stock()
        elif goal != "catalogue":
            self.recipe(goal == "annuler")

    def snapshot(self):
        return (
            self.page.locator("main").inner_text()[:700]
            if self.page.locator("main").count()
            else ""
        )


def profile_run(browser, context, goal, persona, web_url, engine):
    profile_name = f"{goal}/{context.name}"
    ctx = browser.new_context(
        viewport={"width": context.width, "height": context.height},
        has_touch=context.input == "touch",
        color_scheme="dark" if context.dark else "light",
        reduced_motion="reduce" if context.reduce_motion else "no-preference",
        locale="fr-FR",
        service_workers="block",
    )
    page = ctx.new_page()
    page.set_default_timeout(2500)
    book = Book(engine, goal in ("recette", "annuler"))
    network = []

    def route(request):
        if urlparse(request.request.url).hostname not in (
            "localhost",
            "127.0.0.1",
            "::1",
        ):
            network.append(urlparse(request.request.url).hostname)
            request.abort()
        else:
            book.respond(request, web_url)

    ctx.route("**/*", route)
    journey = Journey(page, context, book)
    journey.facts = {}
    observation = None
    cut = None
    try:
        page.goto(web_url)
        page.get_by_role("button", name="Accueil", exact=True).wait_for()
        if context.text_scale != 1:
            page.add_style_tag(
                content=f"html {{ font-size:{context.text_scale*100}% !important; }}"
            )
        journey.run(goal)
        cut = len(journey.trace)
        journey.catalogue(goal)
    except (Blocked, BrowserError) as error:
        observation = str(error).split("Call log:")[0].strip()
    actions = sum("action" in event for event in journey.trace)
    tabs = sum(event.get("tabulations", 0) for event in journey.trace)
    segments = {}
    for name, events, budget in (
        (
            goal,
            journey.trace if cut is None else journey.trace[:cut],
            LIMITS.get(goal, 0),
        ),
        ("catalogue", journey.trace[cut:] if cut is not None else [], 18),
    ):
        if not events:
            continue
        gestures = sum("action" in event for event in events)
        keystrokes = sum(event.get("tabulations", 0) for event in events)
        segments[name] = {"gestes": gestures, "tabulations": keystrokes}
        if keystrokes > 18:
            journey.friction.append(
                f"{name} : {keystrokes} tabulations (seuil de revue : 18)."
            )
        if gestures > budget:
            journey.friction.append(
                f"{name} : {gestures} gestes (seuil de revue : {budget})."
            )
    if page.evaluate("document.documentElement.scrollWidth > innerWidth"):
        journey.friction.append("Débordement horizontal.")
    if network:
        journey.friction.append(
            "Requête externe bloquée : " + ", ".join(sorted(set(network)))
        )
    result = {
        "profil": profile_name,
        "persona": persona,
        "contexte": asdict(context),
        "objectif": goal,
        "réussi": observation is None,
        "blocage": observation,
        "frictions": journey.friction,
        "gestes": actions,
        "tabulations": tabs,
        "séquences": segments,
        "trace": journey.trace,
        "observations": journey.facts,
        "mutations": book.actions,
    }
    if observation:
        result["écran"] = journey.snapshot()
    ctx.close()
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--web", default="http://localhost:3000/food/")
    parser.add_argument(
        "--platform",
        type=Path,
        default=Path(__file__).resolve().parents[3] / "pepsgoal-platform",
    )
    parser.add_argument("--chromium", default="/usr/bin/chromium")
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument(
        "--profil", help="Un profil, par exemple produit/tactile-compact"
    )
    args = parser.parse_args()
    if urlparse(args.web).hostname not in ("localhost", "127.0.0.1", "::1"):
        parser.error("--web doit cibler une instance locale.")
    profiles = [
        (ctx, goal, persona)
        for ctx, goal, persona in generate_profiles(CONTEXTS, GOALS)
        if args.profil in (None, goal + "/" + ctx.name)
    ]
    if not profiles:
        parser.error("Profil inconnu.")
    module = args.platform.resolve() / "packages/shared/dist/food.js"
    if not module.exists():
        parser.error("Compiler packages/shared avant l’audit.")
    opener = build_opener(ProxyHandler({}))

    def client_digests():
        files = (
            "food.js",
            "food.css",
            "local-assistant.js",
            "recipe-catalog.js",
            "catalog-ingredients.js",
        )
        digests = {}
        for file in files:
            try:
                with opener.open(
                    args.web.rstrip("/") + "/" + file, timeout=5
                ) as response:
                    digests[file] = hashlib.sha256(response.read()).hexdigest()
            except HTTPError as error:
                if error.code != 404 or file in ("food.js", "food.css"):
                    raise
        return digests

    digests = client_digests()
    engine = subprocess.Popen(
        ["node", str(Path(__file__).with_name("domain.mjs")), str(module)],
        stdin=subprocess.PIPE,
        stdout=subprocess.PIPE,
        text=True,
    )
    try:
        with sync_playwright() as pw:
            browser = pw.chromium.launch(
                executable_path=args.chromium, args=["--no-sandbox"]
            )
            results = []
            for ctx, goal, persona in profiles:
                result = profile_run(browser, ctx, goal, persona, args.web, engine)
                results.append(result)
                print(
                    result["profil"],
                    "OK" if result["réussi"] else result["blocage"],
                    flush=True,
                )
            version = browser.version
            browser.close()
    finally:
        engine.stdin.close()
        engine.wait(timeout=10)
    report = {
        "chromium": version,
        "mesure_utc": datetime.now(timezone.utc).isoformat(),
        "client_web_sha256": digests["food.js"],
        "fichiers_web_sha256": digests,
        "catalogue": "Trois recettes synthétiques, routes de lecture interceptées, réducteur de courses réel.",
        "surface": "web",
        "synthétique": True,
        "profils": results,
    }
    if digests != client_digests():
        raise SystemExit(
            "Le client a été reconstruit pendant la mesure. Relancer le panel."
        )
    args.out.parent.mkdir(parents=True, exist_ok=True)
    args.out.write_text(json.dumps(report, indent=2, ensure_ascii=False) + "\n")
    passed = sum(row["réussi"] for row in results)
    print(f"{passed}/{len(results)} objectifs atteints.")
    return 0 if passed == len(results) else 1


if __name__ == "__main__":
    sys.exit(main())
