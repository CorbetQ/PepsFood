// Adaptateur des données de test. Chaque profil possède son propre instantané.
import { randomUUID } from 'node:crypto';
import { createInterface } from 'node:readline';
import { pathToFileURL } from 'node:url';

const { applyFood, emptyFood, FoodAction } = await import(pathToFileURL(process.argv[2]).href);
for await (const line of createInterface({ input: process.stdin })) {
  try {
    const { book, action } = JSON.parse(line);
    const result = action
      ? applyFood(book, FoodAction.parse(action), new Date(), randomUUID)
      : emptyFood();
    process.stdout.write(JSON.stringify({ result }) + '\n');
  } catch (error) {
    process.stdout.write(JSON.stringify({ error: String(error.message) }) + '\n');
  }
}
