package com.example.recipeapp.ui.profile;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.recipeapp.R;
import com.example.recipeapp.core.util.ImageUtils;
import com.example.recipeapp.databinding.ItemRecipeCardBinding;
import com.example.recipeapp.domain.model.Recipe;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Zajednički adapter za kartice recepata (koristi se na Profilu, Omiljenima i u Pretrazi).
 */
public class RecipeListAdapter extends RecyclerView.Adapter<RecipeListAdapter.VH> {

    public interface Listener {
        void onRecipeClick(Recipe recipe);
        void onFavoriteToggle(Recipe recipe, boolean currentlyFavorite);
        default void onEditClick(Recipe recipe) {}
        default void onDeleteClick(Recipe recipe) {}
    }

    private final List<Recipe> items = new ArrayList<>();
    private final Set<String> favoriteIds = new HashSet<>();
    private final Map<String, Integer> missingCounts = new HashMap<>();
    private boolean showOwnerActions = false;
    private boolean showFavoriteButton = true;
    private final Listener listener;

    public RecipeListAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setShowOwnerActions(boolean showOwnerActions) {
        this.showOwnerActions = showOwnerActions;
        notifyDataSetChanged();
    }

    public void setShowFavoriteButton(boolean show) {
        this.showFavoriteButton = show;
        notifyDataSetChanged();
    }

    public void setFavoriteIds(@Nullable List<String> ids) {
        favoriteIds.clear();
        if (ids != null) favoriteIds.addAll(ids);
        notifyDataSetChanged();
    }

    public void setMissingCounts(@Nullable Map<String, Integer> map) {
        missingCounts.clear();
        if (map != null) missingCounts.putAll(map);
        notifyDataSetChanged();
    }

    public void submitList(List<Recipe> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemRecipeCardBinding binding = ItemRecipeCardBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new VH(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Recipe recipe = items.get(position);
        ItemRecipeCardBinding b = holder.binding;

        ImageUtils.loadImage(b.ivRecipePhoto, recipe.getMainImageUrl(), R.drawable.ic_recipe_placeholder);
        b.tvRecipeTitle.setText(recipe.getTitle());

        String ratingText = recipe.getRatingCount() > 0
                ? String.format(Locale.getDefault(), "★ %.1f (%d)", recipe.getAverageRating(), recipe.getRatingCount())
                : "Bez ocena";
        String meta = "@" + (recipe.getAuthorUsername() != null ? recipe.getAuthorUsername() : "korisnik")
                + " • " + recipe.getTotalPrepTimeMinutes() + " min • "
                + recipe.getServings() + " porcije • " + ratingText;
        b.tvRecipeMeta.setText(meta);

        List<String> tags = new ArrayList<>();
        if (!TextUtils.isEmpty(recipe.getMealTypeName())) tags.add(recipe.getMealTypeName());
        if (!TextUtils.isEmpty(recipe.getDishTypeName())) tags.add(recipe.getDishTypeName());
        if (!TextUtils.isEmpty(recipe.getDietTypeName())) tags.add(recipe.getDietTypeName());
        if (!recipe.getAllergenIds().isEmpty()) {
            tags.add("Alergeni: " + recipe.getAllergenIds().size());
        }
        b.tvRecipeTags.setText(TextUtils.join(" • ", tags));

        // Badge za pretragu po dostupnim namirnicama (Faza 3)
        Integer missing = missingCounts.get(recipe.getId());
        if (missing != null) {
            b.tvMatchBadge.setVisibility(View.VISIBLE);
            if (missing == 0) {
                b.tvMatchBadge.setText("Možete odmah da pripremite (sve namirnice dostupne)");
                b.tvMatchBadge.setBackgroundColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.status_ready_bg));
                b.tvMatchBadge.setTextColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.status_ready_text));
            } else {
                b.tvMatchBadge.setText("Nedostaje namirnica: " + missing);
                b.tvMatchBadge.setBackgroundColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.status_warning_bg));
                b.tvMatchBadge.setTextColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.status_warning_text));
            }
        } else {
            b.tvMatchBadge.setVisibility(View.GONE);
        }

        boolean isFav = favoriteIds.contains(recipe.getId());
        b.btnFavorite.setVisibility(showFavoriteButton ? View.VISIBLE : View.GONE);
        b.btnFavorite.setImageResource(isFav ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
        b.btnFavorite.setOnClickListener(v -> listener.onFavoriteToggle(recipe, isFav));

        b.layoutOwnerActions.setVisibility(showOwnerActions ? View.VISIBLE : View.GONE);
        b.btnEditRecipe.setOnClickListener(v -> listener.onEditClick(recipe));
        b.btnDeleteRecipe.setOnClickListener(v -> listener.onDeleteClick(recipe));

        b.getRoot().setOnClickListener(v -> listener.onRecipeClick(recipe));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ItemRecipeCardBinding binding;

        VH(ItemRecipeCardBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
