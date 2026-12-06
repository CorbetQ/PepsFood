"""Personnes et stratégies fictives. Les prénoms ne désignent aucun participant."""

from dataclasses import dataclass


@dataclass(frozen=True)
class Family:
    context: str
    population: str
    experience: str
    adaptation: str
    people: tuple


# Dans chaque famille, l’ordre suit les cinq intentions de GOALS.
FAMILIES = (
    Family(
        "tactile-compact",
        "Enfant accompagné d’un adulte",
        "débutante",
        "Passer par le raccourci de l’accueil sur petit écran tactile. Saisir un mot avec une faute.",
        (("Mila", 7), ("Ilyes", 9), ("Lou", 10), ("Noé", 8), ("Inès", 11)),
    ),
    Family(
        "tactile-nuit",
        "Senior habitué aux applications",
        "aguerrie",
        "Passer directement par les onglets, avec le mode sombre du téléphone.",
        (("Odile", 68), ("Jacques", 75), ("Nour", 70), ("Annie", 81), ("Pierre", 66)),
    ),
    Family(
        "lecture-agrandie",
        "Personne malvoyante, lecture agrandie",
        "intermédiaire",
        "Lire avec le texte réglé à 150 % sur téléphone et utiliser les commandes tactiles.",
        (("Myriam", 41), ("Gabin", 58), ("Anna", 35), ("Farid", 72), ("Cléo", 29)),
    ),
    Family(
        "clavier-bureau",
        "Personne avec un handicap moteur, sans dispositif de pointage",
        "aguerrie",
        "Naviguer au clavier sur ordinateur. Utiliser Tab, Entrée, Espace et le raccourci Échap pour revenir d’une fiche.",
        (("Arthur", 32), ("Maëlle", 45), ("Mehdi", 56), ("Éva", 24), ("Serge", 64)),
    ),
    Family(
        "tablette-tactile",
        "Senior découvrant les applications de cuisine",
        "débutante",
        "Sur tablette, partir du raccourci visible et chercher le nom courant d’un aliment.",
        (("Monique", 78), ("Ali", 69), ("Irène", 83), ("Claude", 74), ("Suzanne", 86)),
    ),
    Family(
        "souris-mouvements-reduits",
        "Adulte sensible aux animations",
        "intermédiaire",
        "Activer la préférence de réduction des mouvements et utiliser une souris.",
        (("Lina", 31), ("Bruno", 50), ("Camille", 27), ("Yanis", 36), ("Anne", 54)),
    ),
    Family(
        "telephone-paysage",
        "Adolescent autonome",
        "aguerrie",
        "Utiliser les onglets sur un téléphone tactile horizontal à hauteur d’écran limitée.",
        (("Léo", 14), ("Dina", 17), ("Solal", 15), ("Axelle", 16), ("Malo", 13)),
    ),
    Family(
        "clavier-agrandi",
        "Personne ayant besoin d’un texte plus grand et d’un accès au clavier",
        "intermédiaire",
        "Afficher le texte à 125 % en fenêtre compacte et retrouver les commandes par tabulation.",
        (("Dan", 60), ("Sarah", 44), ("Sofia", 67), ("Rémi", 34), ("Elsa", 39)),
    ),
    Family(
        "petit-ordinateur",
        "Adulte peu familiarisé avec les services numériques",
        "débutante",
        "Partir du raccourci de l’accueil et utiliser une souris sur un petit ordinateur.",
        (("Samir", 52), ("Jeanne", 48), ("Xavier", 61), ("Julie", 30), ("Nadia", 42)),
    ),
    Family(
        "tablette-soir",
        "Adulte qui prépare les repas du foyer",
        "intermédiaire",
        "Au tactile sur tablette, lire avec le texte à 125 % et le thème sombre.",
        (("Lucie", 37), ("Karim", 46), ("André", 63), ("Elvire", 55), ("Hugo", 25)),
    ),
)


def age_band(age):
    if age < 13:
        return "7–11 ans"
    if age < 18:
        return "13–17 ans"
    if age < 35:
        return "18–34 ans"
    if age < 65:
        return "35–64 ans"
    return "65 ans et plus"


def profiles(contexts, goals):
    contexts_by_name = {ctx.name: ctx for ctx in contexts}
    for index, goal in enumerate(goals):
        for family in FAMILIES:
            name, age = family.people[index]
            yield contexts_by_name[family.context], goal, {
                "prénom_fictif": name,
                "âge_fictif": age,
                "tranche_d’âge": age_band(age),
                "situation": family.population,
                "aisance_numérique": family.experience,
                "stratégie_jouée": family.adaptation,
            }
