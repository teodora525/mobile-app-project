package com.example.recipeapp.data.remote.firebase;

import android.content.Context;
import android.text.TextUtils;

import com.example.recipeapp.core.util.FirebaseGuard;
import com.example.recipeapp.data.local.AppDatabase;
import com.example.recipeapp.data.local.entity.CachedIngredientEntity;
import com.example.recipeapp.domain.model.Ingredient;
import com.example.recipeapp.domain.model.LookupItem;
import com.example.recipeapp.domain.model.PreparationStep;
import com.example.recipeapp.domain.model.Recipe;
import com.example.recipeapp.domain.model.RecipeIngredient;
import com.example.recipeapp.domain.usecase.AllergenResolver;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Inicijalizuje predefinisane (seed) podatke u lokalnoj Room bazi i Cloud Firestore-u:
 * alergeni, tipovi obroka/jela/ishrane, kategorije namirnica, generičke i brendirane namirnice,
 * i 3 kompletna testna recepta.
 * Unapred određeni admin mejl: admin@kuvarica.rs
 */
public final class SeedDataManager {
    public static final String DEFAULT_ADMIN_EMAIL = "admin@kuvarica.rs";
    private static final String SEED_DOC_ID = "seed_v1";

    private SeedDataManager() {
    }

    public static void ensureLocalAndRemoteSeed(Context context) {
        // 1. Lokalni keš namirnica u Room-u (radi i bez interneta i bez Firebase-a)
        AppDatabase.IO_EXECUTOR.execute(() -> {
            AppDatabase db = AppDatabase.getInstance(context);
            if (db.cachedIngredientDao().countSync() == 0) {
                List<Ingredient> ingredients = buildSeedIngredients();
                List<CachedIngredientEntity> entities = new ArrayList<>();
                for (Ingredient ing : ingredients) {
                    CachedIngredientEntity e = new CachedIngredientEntity();
                    e.id = ing.getId();
                    e.name = ing.getName();
                    e.nameLower = ing.getNameLower();
                    e.categoryId = ing.getCategoryId();
                    e.categoryName = ing.getCategoryName();
                    e.defaultUnit = ing.getDefaultUnit();
                    e.allowOptionalQuantity = ing.isAllowOptionalQuantity();
                    e.type = ing.getType();
                    e.brand = ing.getBrand();
                    e.barcode = ing.getBarcode();
                    e.allergenIdsCsv = TextUtils.join(",", ing.getAllergenIds());
                    entities.add(e);
                }
                db.cachedIngredientDao().upsertAll(entities);
            }
        });

        // 2. Remote Firestore seed (idempotentno preko app_meta/seed_v1)
        FirebaseFirestore firestore = FirebaseGuard.getFirestore();
        if (firestore == null) return;

        firestore.collection(FirestoreCollections.META)
                .document(SEED_DOC_ID)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot != null && snapshot.exists()) {
                        return;
                    }
                    pushSeedToFirestore(firestore);
                });
    }

    private static void pushSeedToFirestore(FirebaseFirestore db) {
        WriteBatch batch = db.batch();

        for (LookupItem item : buildAllergens()) {
            batch.set(db.collection(FirestoreCollections.ALLERGENS).document(item.getId()), item);
        }
        for (LookupItem item : buildMealTypes()) {
            batch.set(db.collection(FirestoreCollections.MEAL_TYPES).document(item.getId()), item);
        }
        for (LookupItem item : buildDishTypes()) {
            batch.set(db.collection(FirestoreCollections.DISH_TYPES).document(item.getId()), item);
        }
        for (LookupItem item : buildDietTypes()) {
            batch.set(db.collection(FirestoreCollections.DIET_TYPES).document(item.getId()), item);
        }
        for (LookupItem item : buildIngredientCategories()) {
            batch.set(db.collection(FirestoreCollections.INGREDIENT_CATEGORIES).document(item.getId()), item);
        }
        for (Ingredient ing : buildSeedIngredients()) {
            batch.set(db.collection(FirestoreCollections.INGREDIENTS).document(ing.getId()), ing);
        }
        for (Recipe recipe : buildSeedRecipes()) {
            batch.set(db.collection(FirestoreCollections.RECIPES).document(recipe.getId()), recipe);
        }

        Map<String, Object> meta = new HashMap<>();
        meta.put("seededAt", System.currentTimeMillis());
        meta.put("version", 1);
        batch.set(db.collection(FirestoreCollections.META).document(SEED_DOC_ID), meta);

        batch.commit();
    }

    public static List<LookupItem> buildAllergens() {
        return Arrays.asList(
                new LookupItem("allergen_gluten", "Gluten"),
                new LookupItem("allergen_milk", "Mleko"),
                new LookupItem("allergen_eggs", "Jaja"),
                new LookupItem("allergen_peanuts", "Kikiriki"),
                new LookupItem("allergen_nuts", "Orašasti plodovi"),
                new LookupItem("allergen_fish", "Riba"),
                new LookupItem("allergen_soy", "Soja"),
                new LookupItem("allergen_sesame", "Susam")
        );
    }

    public static List<LookupItem> buildMealTypes() {
        return Arrays.asList(
                new LookupItem("meal_breakfast", "Doručak"),
                new LookupItem("meal_lunch", "Ručak"),
                new LookupItem("meal_dinner", "Večera"),
                new LookupItem("meal_main", "Glavna jela"),
                new LookupItem("meal_appetizer", "Predjela"),
                new LookupItem("meal_salad", "Salate"),
                new LookupItem("meal_dessert", "Deserti"),
                new LookupItem("meal_drinks", "Pića")
        );
    }

    public static List<LookupItem> buildDishTypes() {
        return Arrays.asList(
                new LookupItem("dish_soup", "Supa"),
                new LookupItem("dish_stew", "Čorba"),
                new LookupItem("dish_pasta", "Testenina"),
                new LookupItem("dish_pizza", "Pica"),
                new LookupItem("dish_sandwich", "Sendvič"),
                new LookupItem("dish_burger", "Burger"),
                new LookupItem("dish_risotto", "Rižoto"),
                new LookupItem("dish_meat", "Jelo od mesa"),
                new LookupItem("dish_fish", "Jelo od ribe"),
                new LookupItem("dish_veggie", "Jelo od povrća"),
                new LookupItem("dish_bakery", "Pekarski proizvod"),
                new LookupItem("dish_cake_small", "Kolač"),
                new LookupItem("dish_cake", "Torta"),
                new LookupItem("dish_pancakes", "Palačinke")
        );
    }

    public static List<LookupItem> buildDietTypes() {
        return Arrays.asList(
                new LookupItem("diet_vegetarian", "Vegetarijanska"),
                new LookupItem("diet_vegan", "Veganska"),
                new LookupItem("diet_fasting", "Posna"),
                new LookupItem("diet_regular", "Mrsna"),
                new LookupItem("diet_chrono", "Hrono"),
                new LookupItem("diet_pescatarian", "Pesketarijanska")
        );
    }

    public static List<LookupItem> buildIngredientCategories() {
        return Arrays.asList(
                new LookupItem("cat_vegetables", "Povrće"),
                new LookupItem("cat_fruits", "Voće"),
                new LookupItem("cat_meat", "Meso"),
                new LookupItem("cat_fish", "Riba"),
                new LookupItem("cat_dairy", "Mlečni proizvodi"),
                new LookupItem("cat_grains", "Žitarice"),
                new LookupItem("cat_spices", "Začini"),
                new LookupItem("cat_nuts", "Orašasti plodovi")
        );
    }

    public static List<Ingredient> buildSeedIngredients() {
        return Arrays.asList(
                new Ingredient("ing_flour", "Pšenično brašno", "cat_grains", "Žitarice", "g", false,
                        Ingredient.TYPE_GENERIC, null, null, Collections.singletonList("allergen_gluten")),
                new Ingredient("ing_milk", "Mleko", "cat_dairy", "Mlečni proizvodi", "ml", false,
                        Ingredient.TYPE_GENERIC, null, null, Collections.singletonList("allergen_milk")),
                new Ingredient("ing_eggs", "Jaja", "cat_dairy", "Mlečni proizvodi", "kom", false,
                        Ingredient.TYPE_GENERIC, null, null, Collections.singletonList("allergen_eggs")),
                new Ingredient("ing_salt", "So", "cat_spices", "Začini", "g", true,
                        Ingredient.TYPE_GENERIC, null, null, Collections.emptyList()),
                new Ingredient("ing_pepper", "Biber", "cat_spices", "Začini", "g", true,
                        Ingredient.TYPE_GENERIC, null, null, Collections.emptyList()),
                new Ingredient("ing_sugar", "Šećer", "cat_spices", "Začini", "g", true,
                        Ingredient.TYPE_GENERIC, null, null, Collections.emptyList()),
                new Ingredient("ing_olive_oil", "Maslinovo ulje", "cat_spices", "Začini", "ml", true,
                        Ingredient.TYPE_GENERIC, null, null, Collections.emptyList()),
                new Ingredient("ing_rice", "Pirinač Arborio", "cat_grains", "Žitarice", "g", false,
                        Ingredient.TYPE_GENERIC, null, null, Collections.emptyList()),
                new Ingredient("ing_mushrooms", "Šampinjoni", "cat_vegetables", "Povrće", "g", false,
                        Ingredient.TYPE_GENERIC, null, null, Collections.emptyList()),
                new Ingredient("ing_onion", "Crni luk", "cat_vegetables", "Povrće", "kom", false,
                        Ingredient.TYPE_GENERIC, null, null, Collections.emptyList()),
                new Ingredient("ing_garlic", "Beli luk", "cat_vegetables", "Povrće", "čen", true,
                        Ingredient.TYPE_GENERIC, null, null, Collections.emptyList()),
                new Ingredient("ing_tomato", "Paradajz", "cat_vegetables", "Povrće", "kom", false,
                        Ingredient.TYPE_GENERIC, null, null, Collections.emptyList()),
                new Ingredient("ing_avocado", "Avokado", "cat_fruits", "Voće", "kom", false,
                        Ingredient.TYPE_GENERIC, null, null, Collections.emptyList()),
                new Ingredient("ing_bread", "Integralni hleb", "cat_grains", "Žitarice", "parče", false,
                        Ingredient.TYPE_GENERIC, null, null, Collections.singletonList("allergen_gluten")),
                new Ingredient("ing_chicken", "Pileći file", "cat_meat", "Meso", "g", false,
                        Ingredient.TYPE_GENERIC, null, null, Collections.emptyList()),
                new Ingredient("ing_salmon", "Losos file", "cat_fish", "Riba", "g", false,
                        Ingredient.TYPE_GENERIC, null, null, Collections.singletonList("allergen_fish")),
                new Ingredient("ing_parmesan", "Parmezan", "cat_dairy", "Mlečni proizvodi", "g", true,
                        Ingredient.TYPE_GENERIC, null, null, Collections.singletonList("allergen_milk")),
                new Ingredient("ing_peanuts", "Kikiriki", "cat_nuts", "Orašasti plodovi", "g", false,
                        Ingredient.TYPE_GENERIC, null, null, Collections.singletonList("allergen_peanuts")),
                // Brendirane namirnice (posebno označene bojom u UI-u)
                new Ingredient("ing_branded_milk", "Moja Kravica mleko 2.8%", "cat_dairy", "Mlečni proizvodi", "ml", false,
                        Ingredient.TYPE_BRANDED, "Imlek", "8600043001016", Collections.singletonList("allergen_milk")),
                new Ingredient("ing_branded_plazma", "Plazma mleveni keks", "cat_grains", "Žitarice", "g", false,
                        Ingredient.TYPE_BRANDED, "Bambi", "8600043010100", Arrays.asList("allergen_gluten", "allergen_milk", "allergen_soy")),
                new Ingredient("ing_branded_nutella", "Nutella krem", "cat_nuts", "Orašasti plodovi", "g", true,
                        Ingredient.TYPE_BRANDED, "Ferrero", "3017620422003", Arrays.asList("allergen_nuts", "allergen_milk", "allergen_soy")),
                new Ingredient("ing_branded_barilla", "Barilla špageti br. 5", "cat_grains", "Žitarice", "g", false,
                        Ingredient.TYPE_BRANDED, "Barilla", "8076800195057", Collections.singletonList("allergen_gluten")),
                new Ingredient("ing_branded_vegeta", "Vegeta original", "cat_spices", "Začini", "g", true,
                        Ingredient.TYPE_BRANDED, "Podravka", "3850104004223", Collections.emptyList())
        );
    }

    public static List<Recipe> buildSeedRecipes() {
        long now = System.currentTimeMillis();

        // Recept 1: Domaće palačinke
        Recipe r1 = new Recipe();
        r1.setId("seed_recipe_pancakes");
        r1.setTitle("Domaće palačinke sa Plazmom i Nutellom");
        r1.setAuthorId("seed_admin");
        r1.setAuthorUsername("admin");
        r1.setAuthorRegion("Srbija, Vojvodina");
        r1.setMealTypeId("meal_dessert");
        r1.setMealTypeName("Deserti");
        r1.setDishTypeId("dish_pancakes");
        r1.setDishTypeName("Palačinke");
        r1.setDietTypeId("diet_vegetarian");
        r1.setDietTypeName("Vegetarijanska");
        r1.setServings(4);
        r1.setTotalPrepTimeMinutes(25);
        r1.setOriginCountry("Srbija");
        r1.setOriginRegion("Vojvodina");
        r1.setOriginCity("Novi Sad");
        r1.setStory("Porodični nedeljni recept koji se sprema za manje od pola sata.");
        r1.setMainImageUrl("https://images.unsplash.com/photo-1528207776546-365bb710ee93?w=800");
        List<RecipeIngredient> r1Ings = Arrays.asList(
                new RecipeIngredient("ing_flour", "Pšenično brašno", Ingredient.TYPE_GENERIC, null, 250.0, "g", null, Collections.singletonList("allergen_gluten")),
                new RecipeIngredient("ing_branded_milk", "Moja Kravica mleko 2.8%", Ingredient.TYPE_BRANDED, "Imlek", 400.0, "ml", null, Collections.singletonList("allergen_milk")),
                new RecipeIngredient("ing_eggs", "Jaja", Ingredient.TYPE_GENERIC, null, 2.0, "kom", null, Collections.singletonList("allergen_eggs")),
                new RecipeIngredient("ing_salt", "So", Ingredient.TYPE_GENERIC, null, null, "g", "prstohvat po ukusu", Collections.emptyList()),
                new RecipeIngredient("ing_branded_plazma", "Plazma mleveni keks", Ingredient.TYPE_BRANDED, "Bambi", 100.0, "g", null, Arrays.asList("allergen_gluten", "allergen_milk", "allergen_soy")),
                new RecipeIngredient("ing_branded_nutella", "Nutella krem", Ingredient.TYPE_BRANDED, "Ferrero", 120.0, "g", null, Arrays.asList("allergen_nuts", "allergen_milk", "allergen_soy"))
        );
        r1.setIngredients(r1Ings);
        r1.setIngredientIds(Arrays.asList("ing_flour", "ing_branded_milk", "ing_eggs", "ing_salt", "ing_branded_plazma", "ing_branded_nutella"));
        r1.setAllergenIds(AllergenResolver.resolveFromIngredients(r1Ings));
        r1.setSteps(Arrays.asList(
                new PreparationStep(1, "Priprema smese", "Umutiti jaja sa prstohvatom soli, dodati mleko i postepeno umešati brašno bez grudvica.", PreparationStep.PREP_NO_HEAT, 5),
                new PreparationStep(2, "Odmaranje testa", "Ostaviti smesu da odstoji 10 minuta na sobnoj temperaturi.", PreparationStep.PREP_NO_HEAT, 10),
                new PreparationStep(3, "Pečenje palačinki", "Na zagrejanom tiganju peći tanke palačinke po 1 minut sa svake strane, zatim filovati Nutellom i Plazmom.", PreparationStep.PREP_FRYING, 10)
        ));
        r1.setPrepTypes(Arrays.asList(PreparationStep.PREP_NO_HEAT, PreparationStep.PREP_FRYING));
        r1.setAverageRating(4.8);
        r1.setRatingCount(5);
        r1.setCreatedAt(now - 86_400_000L * 3);
        r1.setUpdatedAt(r1.getCreatedAt());

        // Recept 2: Posni sendvič sa avokadom
        Recipe r2 = new Recipe();
        r2.setId("seed_recipe_avocado_sandwich");
        r2.setTitle("Brzi posni sendvič sa avokadom i paradajzom");
        r2.setAuthorId("seed_admin");
        r2.setAuthorUsername("admin");
        r2.setAuthorRegion("Srbija, Beograd");
        r2.setMealTypeId("meal_breakfast");
        r2.setMealTypeName("Doručak");
        r2.setDishTypeId("dish_sandwich");
        r2.setDishTypeName("Sendvič");
        r2.setDietTypeId("diet_fasting");
        r2.setDietTypeName("Posna");
        r2.setServings(2);
        r2.setTotalPrepTimeMinutes(10);
        r2.setOriginCountry("Srbija");
        r2.setOriginRegion("Beograd");
        r2.setStory("Lagani doručak bogat zdravim mastima, idealan za radne dane.");
        r2.setMainImageUrl("https://images.unsplash.com/photo-1525351484163-7529414344d8?w=800");
        List<RecipeIngredient> r2Ings = Arrays.asList(
                new RecipeIngredient("ing_bread", "Integralni hleb", Ingredient.TYPE_GENERIC, null, 4.0, "parče", null, Collections.singletonList("allergen_gluten")),
                new RecipeIngredient("ing_avocado", "Avokado", Ingredient.TYPE_GENERIC, null, 1.0, "kom", null, Collections.emptyList()),
                new RecipeIngredient("ing_tomato", "Paradajz", Ingredient.TYPE_GENERIC, null, 1.0, "kom", null, Collections.emptyList()),
                new RecipeIngredient("ing_olive_oil", "Maslinovo ulje", Ingredient.TYPE_GENERIC, null, 15.0, "ml", null, Collections.emptyList()),
                new RecipeIngredient("ing_salt", "So", Ingredient.TYPE_GENERIC, null, null, "g", "po ukusu", Collections.emptyList()),
                new RecipeIngredient("ing_pepper", "Biber", Ingredient.TYPE_GENERIC, null, null, "g", "po ukusu", Collections.emptyList())
        );
        r2.setIngredients(r2Ings);
        r2.setIngredientIds(Arrays.asList("ing_bread", "ing_avocado", "ing_tomato", "ing_olive_oil", "ing_salt", "ing_pepper"));
        r2.setAllergenIds(AllergenResolver.resolveFromIngredients(r2Ings));
        r2.setSteps(Arrays.asList(
                new PreparationStep(1, "Priprema namaza", "Izgnječiti zreo avokado viljuškom, dodati maslinovo ulje, so i biber.", PreparationStep.PREP_NO_HEAT, 5),
                new PreparationStep(2, "Slaganje sendviča", "Namazati avokado na integralni hleb i poređati tanke kriške paradajza.", PreparationStep.PREP_NO_HEAT, 5)
        ));
        r2.setPrepTypes(Collections.singletonList(PreparationStep.PREP_NO_HEAT));
        r2.setAverageRating(4.5);
        r2.setRatingCount(2);
        r2.setCreatedAt(now - 86_400_000L * 2);
        r2.setUpdatedAt(r2.getCreatedAt());

        // Recept 3: Italijanski rižoto sa šampinjonima
        Recipe r3 = new Recipe();
        r3.setId("seed_recipe_risotto");
        r3.setTitle("Kremasti rižoto sa šampinjonima");
        r3.setAuthorId("seed_admin");
        r3.setAuthorUsername("admin");
        r3.setAuthorRegion("Italija, Lombardija");
        r3.setMealTypeId("meal_lunch");
        r3.setMealTypeName("Ručak");
        r3.setDishTypeId("dish_risotto");
        r3.setDishTypeName("Rižoto");
        r3.setDietTypeId("diet_vegetarian");
        r3.setDietTypeName("Vegetarijanska");
        r3.setServings(4);
        r3.setTotalPrepTimeMinutes(35);
        r3.setOriginCountry("Italija");
        r3.setOriginRegion("Lombardija");
        r3.setOriginCity("Milano");
        r3.setStory("Klasičan severnoitalijanski kremasti rižoto sa mirisnim pečurkama i parmezanom.");
        r3.setMainImageUrl("https://images.unsplash.com/photo-1476124369491-e7addf5db371?w=800");
        List<RecipeIngredient> r3Ings = Arrays.asList(
                new RecipeIngredient("ing_rice", "Pirinač Arborio", Ingredient.TYPE_GENERIC, null, 300.0, "g", null, Collections.emptyList()),
                new RecipeIngredient("ing_mushrooms", "Šampinjoni", Ingredient.TYPE_GENERIC, null, 250.0, "g", null, Collections.emptyList()),
                new RecipeIngredient("ing_onion", "Crni luk", Ingredient.TYPE_GENERIC, null, 1.0, "kom", null, Collections.emptyList()),
                new RecipeIngredient("ing_garlic", "Beli luk", Ingredient.TYPE_GENERIC, null, 2.0, "čen", null, Collections.emptyList()),
                new RecipeIngredient("ing_parmesan", "Parmezan", Ingredient.TYPE_GENERIC, null, 60.0, "g", null, Collections.singletonList("allergen_milk")),
                new RecipeIngredient("ing_branded_vegeta", "Vegeta original", Ingredient.TYPE_BRANDED, "Podravka", 10.0, "g", null, Collections.emptyList())
        );
        r3.setIngredients(r3Ings);
        r3.setIngredientIds(Arrays.asList("ing_rice", "ing_mushrooms", "ing_onion", "ing_garlic", "ing_parmesan", "ing_branded_vegeta"));
        r3.setAllergenIds(AllergenResolver.resolveFromIngredients(r3Ings));
        r3.setSteps(Arrays.asList(
                new PreparationStep(1, "Dinstanje luka i pečuraka", "Sitno iseckati crni i beli luk i dinstati na maslinovom ulju sa listićima šampinjona.", PreparationStep.PREP_STEWING, 10),
                new PreparationStep(2, "Kuvanje pirinča", "Dodati pirinač, kratko propržiti, pa postepeno dolivati toplu vodu sa Vegetom uz mešanje.", PreparationStep.PREP_BOILING, 20),
                new PreparationStep(3, "Završni dodir", "Skloniti sa vatre i umešati rendani parmezan dok ne postane kremasto.", PreparationStep.PREP_NO_HEAT, 5)
        ));
        r3.setPrepTypes(Arrays.asList(PreparationStep.PREP_STEWING, PreparationStep.PREP_BOILING, PreparationStep.PREP_NO_HEAT));
        r3.setAverageRating(4.9);
        r3.setRatingCount(4);
        r3.setCreatedAt(now - 86_400_000L);
        r3.setUpdatedAt(r3.getCreatedAt());

        return Arrays.asList(r1, r2, r3);
    }
}
