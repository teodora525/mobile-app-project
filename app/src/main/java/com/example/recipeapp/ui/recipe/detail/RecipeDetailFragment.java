package com.example.recipeapp.ui.recipe.detail;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.example.recipeapp.R;
import com.example.recipeapp.core.util.ImageUtils;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.local.AppDatabase;
import com.example.recipeapp.data.repository.CatalogRepository;
import com.example.recipeapp.data.repository.CommentRatingRepository;
import com.example.recipeapp.data.repository.RecipeRepository;
import com.example.recipeapp.data.repository.UserRepository;
import com.example.recipeapp.databinding.FragmentRecipeDetailBinding;
import com.example.recipeapp.databinding.ItemCommentBinding;
import com.example.recipeapp.domain.model.Comment;
import com.example.recipeapp.domain.model.ContentReport;
import com.example.recipeapp.domain.model.PreparationStep;
import com.example.recipeapp.domain.model.Recipe;
import com.example.recipeapp.domain.model.RecipeIngredient;
import com.example.recipeapp.domain.model.User;
import com.example.recipeapp.domain.usecase.RecipeScalingCalculator;
import com.example.recipeapp.ui.auth.SessionViewModel;
import com.example.recipeapp.ui.report.ReportDialogHelper;
import com.example.recipeapp.ui.shopping.AddFromRecipeDialogHelper;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Detalji recepta sa:
 * - automatskim alergenima i brendiranim namirnicama (tačka 3)
 * - dinamičkim skaliranjem (tačka 4)
 * - modifikacijama / fork vezama (tačka 5)
 * - ocenjivanjem 1-5 i diskusijom sa slikama i odgovorima (tačka 8)
 * - prijavljivanjem recepta, komentara i fotografija (tačka 9)
 * - pokretanjem Režima kuvanja (tačka 14)
 */
public class RecipeDetailFragment extends Fragment {
    private FragmentRecipeDetailBinding binding;
    private SessionViewModel sessionViewModel;
    private final RecipeRepository recipeRepository = new RecipeRepository();
    private final UserRepository userRepository = new UserRepository();
    private final CommentRatingRepository commentRatingRepository = new CommentRatingRepository();

    private String recipeId;
    @Nullable
    private Recipe currentRecipe;
    private int selectedServings = 4;
    private final Map<String, String> allergenNameMap = CatalogRepository.buildDefaultAllergenNameMap();

    // Discussion state (tačka 8)
    private List<Comment> allComments = new ArrayList<>();
    private boolean sortCommentsNewestFirst = true;
    @Nullable
    private Comment replyingToComment = null;
    private final List<String> pendingCommentPhotos = new ArrayList<>();
    private final SimpleDateFormat commentDateFormat = new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault());

    private final ActivityResultLauncher<String> pickCommentImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), this::onCommentPhotoPicked);

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentRecipeDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        sessionViewModel = new ViewModelProvider(requireActivity()).get(SessionViewModel.class);

        if (getArguments() != null) {
            recipeId = getArguments().getString("recipeId", "");
        }
        if (TextUtils.isEmpty(recipeId)) {
            Toast.makeText(requireContext(), "Recept nije pronađen.", Toast.LENGTH_SHORT).show();
            Navigation.findNavController(view).navigateUp();
            return;
        }

        setupScalingControls();
        setupDiscussionControls();
        loadRecipe();
    }

    private void setupScalingControls() {
        binding.btnServingsMinus.setOnClickListener(v -> {
            if (selectedServings > 1) setSelectedServings(selectedServings - 1);
        });
        binding.btnServingsPlus.setOnClickListener(v -> {
            if (selectedServings < 50) setSelectedServings(selectedServings + 1);
        });

        binding.chipServings2.setOnClickListener(v -> setSelectedServings(2));
        binding.chipServings4.setOnClickListener(v -> setSelectedServings(4));
        binding.chipServings6.setOnClickListener(v -> setSelectedServings(6));
        binding.chipServings8.setOnClickListener(v -> setSelectedServings(8));
    }

    private void setupDiscussionControls() {
        binding.btnSubmitRating.setOnClickListener(v -> submitUserRating());
        binding.btnSortComments.setOnClickListener(v -> {
            sortCommentsNewestFirst = !sortCommentsNewestFirst;
            binding.btnSortComments.setText(sortCommentsNewestFirst ? "Najnoviji ↓" : "Najstariji ↑");
            renderComments();
        });
        binding.btnAttachCommentPhoto.setOnClickListener(v -> pickCommentImageLauncher.launch("image/*"));
        binding.btnCancelReply.setOnClickListener(v -> clearReplyTarget());
        binding.btnPostComment.setOnClickListener(v -> postComment());
    }

    private void setSelectedServings(int servings) {
        this.selectedServings = Math.max(1, servings);
        binding.tvServingsCount.setText(String.valueOf(this.selectedServings));
        binding.chipServings2.setChecked(this.selectedServings == 2);
        binding.chipServings4.setChecked(this.selectedServings == 4);
        binding.chipServings6.setChecked(this.selectedServings == 6);
        binding.chipServings8.setChecked(this.selectedServings == 8);
        if (currentRecipe != null) {
            renderIngredients(currentRecipe);
        }
    }

    private void loadRecipe() {
        binding.progressBar.setVisibility(View.VISIBLE);
        binding.layoutContent.setVisibility(View.GONE);

        recipeRepository.getRecipeById(recipeId, new ResultCallback<Recipe>() {
            @Override
            public void onSuccess(Recipe recipe) {
                if (!isAdded() || binding == null) return;
                binding.progressBar.setVisibility(View.GONE);
                binding.layoutContent.setVisibility(View.VISIBLE);
                currentRecipe = recipe;
                bindRecipe(recipe);
                loadModifications(recipe.getId());
                loadUserRating(recipe.getId());
                loadComments(recipe.getId());
            }

            @Override
            public void onError(String message) {
                if (!isAdded() || binding == null) return;
                binding.progressBar.setVisibility(View.GONE);
                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
                Navigation.findNavController(binding.getRoot()).navigateUp();
            }
        });
    }

    private void bindRecipe(Recipe recipe) {
        ImageUtils.loadImage(binding.ivMainPhoto, recipe.getMainImageUrl(), R.drawable.ic_recipe_placeholder);
        // Klik na glavnu fotografiju omogućava prijavu neprikladne fotografije (tačka 9)
        if (!TextUtils.isEmpty(recipe.getMainImageUrl())) {
            binding.ivMainPhoto.setOnClickListener(v -> showPhotoActionsDialog(
                    recipe.getId(), recipe.getMainImageUrl(), "Glavna fotografija recepta \"" + recipe.getTitle() + "\""));
        } else {
            binding.ivMainPhoto.setOnClickListener(null);
        }

        binding.tvTitle.setText(recipe.getTitle());

        String authorName = !TextUtils.isEmpty(recipe.getAuthorUsername()) ? recipe.getAuthorUsername() : "korisnik";
        binding.tvAuthor.setText("Autor: @" + authorName);
        binding.tvAuthor.setOnClickListener(v -> {
            if (!TextUtils.isEmpty(recipe.getAuthorId()) && !recipe.getAuthorId().startsWith("seed_")) {
                Bundle args = new Bundle();
                args.putString("userId", recipe.getAuthorId());
                Navigation.findNavController(v).navigate(R.id.profileFragment, args);
            }
        });

        updateOriginAndRatingHeader(recipe);

        // Modification banner (tačka 5)
        if (recipe.isModification()) {
            binding.cardModificationBanner.setVisibility(View.VISIBLE);
            String origTitle = !TextUtils.isEmpty(recipe.getOriginalRecipeTitle())
                    ? recipe.getOriginalRecipeTitle() : "originalni recept";
            binding.tvModificationLink.setText("Ovaj recept je modifikacija recepta \"" + origTitle + "\".");
            if (!TextUtils.isEmpty(recipe.getModificationExplanation())) {
                binding.tvModificationExplanation.setVisibility(View.VISIBLE);
                binding.tvModificationExplanation.setText("Objašnjenje izmena: " + recipe.getModificationExplanation());
            } else {
                binding.tvModificationExplanation.setVisibility(View.GONE);
            }
            binding.cardModificationBanner.setOnClickListener(v -> {
                Bundle args = new Bundle();
                args.putString("recipeId", recipe.getOriginalRecipeId());
                Navigation.findNavController(v).navigate(R.id.recipeDetailFragment, args);
            });
        } else {
            binding.cardModificationBanner.setVisibility(View.GONE);
        }

        // Meta chips
        binding.chipGroupMeta.removeAllViews();
        addInfoChip(binding.chipGroupMeta, recipe.getMealTypeName());
        addInfoChip(binding.chipGroupMeta, recipe.getDishTypeName());
        addInfoChip(binding.chipGroupMeta, recipe.getDietTypeName());

        // Allergens
        binding.chipGroupAllergens.removeAllViews();
        if (recipe.getAllergenIds().isEmpty()) {
            binding.tvNoAllergens.setVisibility(View.VISIBLE);
        } else {
            binding.tvNoAllergens.setVisibility(View.GONE);
            int bg = ContextCompat.getColor(requireContext(), R.color.allergen_chip_bg);
            int fg = ContextCompat.getColor(requireContext(), R.color.allergen_chip_text);
            for (String allergenId : recipe.getAllergenIds()) {
                String label = allergenNameMap.containsKey(allergenId) ? allergenNameMap.get(allergenId) : allergenId;
                Chip chip = new Chip(requireContext());
                chip.setText(label);
                chip.setClickable(false);
                chip.setChipBackgroundColor(ColorStateList.valueOf(bg));
                chip.setTextColor(fg);
                binding.chipGroupAllergens.addView(chip);
            }
        }

        // Story
        if (!TextUtils.isEmpty(recipe.getStory())) {
            binding.cardStory.setVisibility(View.VISIBLE);
            binding.tvStory.setText(recipe.getStory());
        } else {
            binding.cardStory.setVisibility(View.GONE);
        }

        // Video
        if (!TextUtils.isEmpty(recipe.getVideoUrl())) {
            binding.btnWatchVideo.setVisibility(View.VISIBLE);
            binding.btnWatchVideo.setOnClickListener(v -> openVideo(recipe.getVideoUrl()));
        } else {
            binding.btnWatchVideo.setVisibility(View.GONE);
        }

        // Report recipe (tačka 9)
        binding.btnReportRecipe.setOnClickListener(v -> ReportDialogHelper.show(
                requireContext(),
                sessionViewModel.getCurrentUser().getValue(),
                ContentReport.TARGET_RECIPE,
                recipe.getId(),
                recipe.getId(),
                recipe.getTitle(),
                recipe.getMainImageUrl()
        ));

        // Extra photos (klik omogućava prijavu fotografije)
        binding.containerExtraPhotos.removeAllViews();
        if (!recipe.getAdditionalImageUrls().isEmpty()) {
            binding.layoutExtraPhotos.setVisibility(View.VISIBLE);
            int sizePx = Math.round(110 * getResources().getDisplayMetrics().density);
            int marginPx = Math.round(8 * getResources().getDisplayMetrics().density);
            for (String photoUrl : recipe.getAdditionalImageUrls()) {
                ImageView iv = new ImageView(requireContext());
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sizePx, sizePx);
                lp.setMarginEnd(marginPx);
                iv.setLayoutParams(lp);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                ImageUtils.loadImage(iv, photoUrl, R.drawable.ic_recipe_placeholder);
                iv.setOnClickListener(v -> showPhotoActionsDialog(
                        recipe.getId(), photoUrl, "Dodatna fotografija recepta \"" + recipe.getTitle() + "\""));
                binding.containerExtraPhotos.addView(iv);
            }
        } else {
            binding.layoutExtraPhotos.setVisibility(View.GONE);
        }

        // Servings & Ingredients
        int baseServings = Math.max(1, recipe.getServings());
        binding.tvOriginalServingsHint.setText("Originalno za " + baseServings + " osobe (skaliranje ne menja original).");
        setSelectedServings(baseServings);

        // Dodavanje sastojaka iz recepta na listu za kupovinu (tačka 11.1 — poštuje skalirane količine!)
        binding.btnAddToShoppingList.setOnClickListener(v ->
                AddFromRecipeDialogHelper.show(
                        requireContext(),
                        sessionViewModel.getCurrentUser().getValue(),
                        recipe,
                        selectedServings
                ));

        // Steps
        renderSteps(recipe);

        // Cooking Mode button (tačka 14)
        binding.btnStartCooking.setOnClickListener(v -> {
            if (recipe.getSteps().isEmpty()) {
                Toast.makeText(requireContext(), "Recept nema definisane korake pripreme.", Toast.LENGTH_SHORT).show();
                return;
            }
            Bundle args = new Bundle();
            args.putString("recipeId", recipe.getId());
            args.putInt("scaledServings", selectedServings);
            Navigation.findNavController(v).navigate(R.id.cookingModeFragment, args);
        });

        // Fork button (tačka 5)
        binding.btnForkRecipe.setOnClickListener(v -> {
            User current = sessionViewModel.getCurrentUser().getValue();
            if (current == null) {
                Toast.makeText(requireContext(), "Prijavite se da biste kreirali modifikaciju recepta.", Toast.LENGTH_SHORT).show();
                Navigation.findNavController(v).navigate(R.id.loginFragment);
                return;
            }
            Bundle args = new Bundle();
            args.putString("mode", "FORK");
            args.putString("recipeId", recipe.getId());
            Navigation.findNavController(v).navigate(R.id.recipeFormFragment, args);
        });

        // Favorite & Owner Actions
        sessionViewModel.getCurrentUser().observe(getViewLifecycleOwner(), currentUser -> {
            if (binding == null) return;
            boolean isFav = currentUser != null && currentUser.getFavoriteRecipeIds().contains(recipe.getId());
            binding.btnFavorite.setImageResource(isFav ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
            binding.btnFavorite.setOnClickListener(v -> toggleFavorite(recipe, isFav));

            boolean canEdit = currentUser != null && (currentUser.getUid().equals(recipe.getAuthorId()) || currentUser.isAdmin());
            binding.layoutOwnerActions.setVisibility(canEdit ? View.VISIBLE : View.GONE);
            binding.btnEdit.setOnClickListener(v -> {
                Bundle args = new Bundle();
                args.putString("mode", "EDIT");
                args.putString("recipeId", recipe.getId());
                Navigation.findNavController(v).navigate(R.id.recipeFormFragment, args);
            });
            binding.btnDelete.setOnClickListener(v -> confirmDeleteRecipe(recipe));
        });
    }

    private void updateOriginAndRatingHeader(Recipe recipe) {
        String origin = buildOriginText(recipe);
        String ratingText = recipe.getRatingCount() > 0
                ? String.format(Locale.getDefault(), "★ %.1f (%d)", recipe.getAverageRating(), recipe.getRatingCount())
                : "Bez ocena";
        binding.tvOriginAndTime.setText(
                recipe.getTotalPrepTimeMinutes() + " min • " + ratingText
                        + (!TextUtils.isEmpty(origin) ? " • " + origin : "")
        );
        binding.tvRatingSummary.setText(recipe.getRatingCount() > 0
                ? String.format(Locale.getDefault(), "Prosečna ocena: ★ %.1f (%d ocena)",
                recipe.getAverageRating(), recipe.getRatingCount())
                : "Ovaj recept još uvek nema ocena.");
    }

    // --- Ratings (tačka 8) ---

    private void loadUserRating(String recipeId) {
        User current = sessionViewModel.getCurrentUser().getValue();
        if (current == null) {
            binding.tvUserRatingHint.setText("Prijavite se da biste ocenili recept.");
            return;
        }
        commentRatingRepository.getUserRating(recipeId, current.getUid(), new ResultCallback<Integer>() {
            @Override
            public void onSuccess(Integer stars) {
                if (!isAdded() || binding == null) return;
                if (stars != null && stars >= 1) {
                    binding.ratingBarUser.setRating(stars);
                    binding.tvUserRatingHint.setText("Vaša ocena: " + stars + " ★ (možete je izmeniti)");
                    binding.btnSubmitRating.setText("Izmeni ocenu");
                } else {
                    binding.ratingBarUser.setRating(0f);
                    binding.tvUserRatingHint.setText("Izaberite od 1 do 5 zvezdica.");
                    binding.btnSubmitRating.setText("Oceni");
                }
            }

            @Override
            public void onError(String message) {}
        });
    }

    private void submitUserRating() {
        User current = sessionViewModel.getCurrentUser().getValue();
        if (current == null) {
            Toast.makeText(requireContext(), "Prijavite se da biste ocenili recept.", Toast.LENGTH_SHORT).show();
            return;
        }
        int stars = Math.round(binding.ratingBarUser.getRating());
        if (stars < 1 || stars > 5) {
            Toast.makeText(requireContext(), "Izaberite između 1 i 5 zvezdica.", Toast.LENGTH_SHORT).show();
            return;
        }
        binding.btnSubmitRating.setEnabled(false);
        commentRatingRepository.submitRating(recipeId, current.getUid(), stars,
                new ResultCallback<CommentRatingRepository.RatingSummary>() {
                    @Override
                    public void onSuccess(CommentRatingRepository.RatingSummary summary) {
                        if (!isAdded() || binding == null) return;
                        binding.btnSubmitRating.setEnabled(true);
                        if (currentRecipe != null) {
                            currentRecipe.setAverageRating(summary.averageRating);
                            currentRecipe.setRatingCount(summary.ratingCount);
                            updateOriginAndRatingHeader(currentRecipe);
                        }
                        binding.tvUserRatingHint.setText("Vaša ocena: " + stars + " ★ (možete je izmeniti)");
                        binding.btnSubmitRating.setText("Izmeni ocenu");
                        Toast.makeText(requireContext(), "Ocena je sačuvana!", Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String message) {
                        if (!isAdded() || binding == null) return;
                        binding.btnSubmitRating.setEnabled(true);
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    // --- Discussion / Comments (tačka 8) ---

    private void loadComments(String recipeId) {
        commentRatingRepository.getComments(recipeId, new ResultCallback<List<Comment>>() {
            @Override
            public void onSuccess(List<Comment> data) {
                if (!isAdded() || binding == null) return;
                allComments = data != null ? data : new ArrayList<>();
                renderComments();
            }

            @Override
            public void onError(String message) {}
        });
    }

    private void onCommentPhotoPicked(@Nullable Uri uri) {
        if (uri == null || !isAdded()) return;
        AppDatabase.IO_EXECUTOR.execute(() -> {
            String dataUri = ImageUtils.uriToBase64DataUri(requireContext(), uri);
            if (!isAdded()) return;
            requireActivity().runOnUiThread(() -> {
                if (binding == null) return;
                if (dataUri != null) {
                    pendingCommentPhotos.add(dataUri);
                    binding.tvCommentPhotosCount.setText("Priloženo slika: " + pendingCommentPhotos.size());
                } else {
                    Toast.makeText(requireContext(), "Nije moguće učitati sliku.", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void setReplyTarget(Comment parent) {
        replyingToComment = parent;
        binding.layoutReplyBanner.setVisibility(View.VISIBLE);
        binding.tvReplyTarget.setText("Odgovor na komentar korisnika @" + parent.getAuthorUsername());
        binding.etNewComment.requestFocus();
    }

    private void clearReplyTarget() {
        replyingToComment = null;
        if (binding != null) {
            binding.layoutReplyBanner.setVisibility(View.GONE);
        }
    }

    private void postComment() {
        User current = sessionViewModel.getCurrentUser().getValue();
        if (current == null) {
            Toast.makeText(requireContext(), "Prijavite se da biste ostavili komentar.", Toast.LENGTH_SHORT).show();
            return;
        }
        String text = binding.etNewComment.getText() != null
                ? binding.etNewComment.getText().toString().trim() : "";
        if (TextUtils.isEmpty(text) && pendingCommentPhotos.isEmpty()) {
            Toast.makeText(requireContext(), "Unesite tekst komentara ili priložite sliku.", Toast.LENGTH_SHORT).show();
            return;
        }

        Comment c = new Comment();
        c.setRecipeId(recipeId);
        if (replyingToComment != null) {
            // Ako odgovara na već ugnježdeni odgovor, vezujemo za root roditelja radi preglednosti
            String parentId = !TextUtils.isEmpty(replyingToComment.getParentCommentId())
                    ? replyingToComment.getParentCommentId() : replyingToComment.getId();
            c.setParentCommentId(parentId);
        }
        c.setAuthorId(current.getUid());
        c.setAuthorUsername(current.getUsername());
        c.setText(text);
        c.setImageUrls(new ArrayList<>(pendingCommentPhotos));

        binding.btnPostComment.setEnabled(false);
        commentRatingRepository.addComment(c, new ResultCallback<Comment>() {
            @Override
            public void onSuccess(Comment saved) {
                if (!isAdded() || binding == null) return;
                binding.btnPostComment.setEnabled(true);
                binding.etNewComment.setText("");
                pendingCommentPhotos.clear();
                binding.tvCommentPhotosCount.setText("");
                clearReplyTarget();
                loadComments(recipeId);
                Toast.makeText(requireContext(), "Komentar je objavljen.", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String message) {
                if (!isAdded() || binding == null) return;
                binding.btnPostComment.setEnabled(true);
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void renderComments() {
        if (binding == null) return;
        binding.containerComments.removeAllViews();
        binding.tvCommentsHeader.setText("Diskusija (" + allComments.size() + ")");

        if (allComments.isEmpty()) {
            binding.tvCommentsEmpty.setVisibility(View.VISIBLE);
            return;
        }
        binding.tvCommentsEmpty.setVisibility(View.GONE);

        List<Comment> topLevel = new ArrayList<>();
        Map<String, List<Comment>> repliesByParent = new HashMap<>();

        for (Comment c : allComments) {
            if (TextUtils.isEmpty(c.getParentCommentId())) {
                topLevel.add(c);
            } else {
                repliesByParent.computeIfAbsent(c.getParentCommentId(), k -> new ArrayList<>()).add(c);
            }
        }

        topLevel.sort((a, b) -> sortCommentsNewestFirst
                ? Long.compare(b.getCreatedAt(), a.getCreatedAt())
                : Long.compare(a.getCreatedAt(), b.getCreatedAt()));

        for (Comment parent : topLevel) {
            binding.containerComments.addView(buildCommentView(parent, false));
            List<Comment> replies = repliesByParent.get(parent.getId());
            if (replies != null) {
                replies.sort((a, b) -> Long.compare(a.getCreatedAt(), b.getCreatedAt()));
                for (Comment reply : replies) {
                    binding.containerComments.addView(buildCommentView(reply, true));
                }
            }
        }
    }

    private View buildCommentView(Comment comment, boolean isReply) {
        ItemCommentBinding cb = ItemCommentBinding.inflate(LayoutInflater.from(requireContext()),
                binding.containerComments, false);

        if (isReply) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginStart(Math.round(28 * getResources().getDisplayMetrics().density));
            lp.bottomMargin = Math.round(8 * getResources().getDisplayMetrics().density);
            cb.getRoot().setLayoutParams(lp);
        }

        cb.tvCommentAuthor.setText("@" + (comment.getAuthorUsername() != null ? comment.getAuthorUsername() : "korisnik"));
        cb.tvCommentDate.setText(commentDateFormat.format(new Date(comment.getCreatedAt())));
        cb.tvCommentText.setText(comment.getText());

        // Slike uz komentar (klik na sliku omogućava prijavu fotografije)
        cb.containerCommentPhotos.removeAllViews();
        if (!comment.getImageUrls().isEmpty()) {
            cb.scrollCommentPhotos.setVisibility(View.VISIBLE);
            int size = Math.round(92 * getResources().getDisplayMetrics().density);
            int margin = Math.round(6 * getResources().getDisplayMetrics().density);
            for (String url : comment.getImageUrls()) {
                ImageView iv = new ImageView(requireContext());
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
                lp.setMarginEnd(margin);
                iv.setLayoutParams(lp);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                ImageUtils.loadImage(iv, url, R.drawable.ic_recipe_placeholder);
                iv.setOnClickListener(v -> showPhotoActionsDialog(
                        comment.getId(), url, "Fotografija iz komentara korisnika @" + comment.getAuthorUsername()));
                cb.containerCommentPhotos.addView(iv);
            }
        } else {
            cb.scrollCommentPhotos.setVisibility(View.GONE);
        }

        User current = sessionViewModel.getCurrentUser().getValue();
        boolean isOwner = current != null && current.getUid().equals(comment.getAuthorId());

        cb.btnReplyComment.setOnClickListener(v -> {
            if (current == null) {
                Toast.makeText(requireContext(), "Prijavite se da biste odgovorili.", Toast.LENGTH_SHORT).show();
                return;
            }
            setReplyTarget(comment);
        });

        cb.btnEditComment.setVisibility(isOwner ? View.VISIBLE : View.GONE);
        cb.btnDeleteComment.setVisibility(isOwner ? View.VISIBLE : View.GONE);

        cb.btnEditComment.setOnClickListener(v -> showEditCommentDialog(comment));
        cb.btnDeleteComment.setOnClickListener(v -> confirmDeleteComment(comment));
        cb.btnReportComment.setOnClickListener(v -> ReportDialogHelper.show(
                requireContext(),
                current,
                ContentReport.TARGET_COMMENT,
                comment.getId(),
                recipeId,
                "@" + comment.getAuthorUsername() + ": " + comment.getText(),
                comment.getImageUrls().isEmpty() ? null : comment.getImageUrls().get(0)
        ));

        return cb.getRoot();
    }

    private void showEditCommentDialog(Comment comment) {
        EditText et = new EditText(requireContext());
        et.setText(comment.getText());
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        et.setPadding(pad, pad, pad, pad);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Izmeni komentar")
                .setView(et)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.btn_save, (d, w) -> {
                    String updatedText = et.getText().toString().trim();
                    if (TextUtils.isEmpty(updatedText)) {
                        Toast.makeText(requireContext(), "Komentar ne može biti prazan.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    commentRatingRepository.updateComment(recipeId, comment.getId(),
                            updatedText, comment.getImageUrls(), new ResultCallback<Void>() {
                                @Override
                                public void onSuccess(Void data) {
                                    if (!isAdded()) return;
                                    loadComments(recipeId);
                                    Toast.makeText(requireContext(), "Komentar je izmenjen.", Toast.LENGTH_SHORT).show();
                                }

                                @Override
                                public void onError(String message) {
                                    if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                                }
                            });
                })
                .show();
    }

    private void confirmDeleteComment(Comment comment) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Brisanje komentara")
                .setMessage("Da li ste sigurni da želite da obrišete svoj komentar?")
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton("Obriši", (d, w) ->
                        commentRatingRepository.deleteComment(recipeId, comment.getId(), new ResultCallback<Void>() {
                            @Override
                            public void onSuccess(Void data) {
                                if (!isAdded()) return;
                                loadComments(recipeId);
                                Toast.makeText(requireContext(), "Komentar je obrisan.", Toast.LENGTH_SHORT).show();
                            }

                            @Override
                            public void onError(String message) {
                                if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                            }
                        }))
                .show();
    }

    private void showPhotoActionsDialog(String targetId, String photoUrl, String previewLabel) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Fotografija")
                .setMessage(previewLabel)
                .setNegativeButton("Zatvori", null)
                .setPositiveButton("Prijavi fotografiju", (d, w) -> ReportDialogHelper.show(
                        requireContext(),
                        sessionViewModel.getCurrentUser().getValue(),
                        ContentReport.TARGET_PHOTO,
                        targetId,
                        recipeId,
                        previewLabel,
                        photoUrl
                ))
                .show();
    }

    // --- Ingredients, Steps, Modifications ---

    private void renderIngredients(Recipe recipe) {
        binding.containerIngredients.removeAllViews();
        int brandedColor = ContextCompat.getColor(requireContext(), R.color.branded_ingredient_text);
        int normalColor = ContextCompat.getColor(requireContext(), R.color.md_theme_onSurface);
        int baseServings = Math.max(1, recipe.getServings());

        for (RecipeIngredient ing : recipe.getIngredients()) {
            TextView tv = new TextView(requireContext());
            String line = "• " + RecipeScalingCalculator.formatIngredientDisplay(ing, baseServings, selectedServings);
            tv.setText(line);
            tv.setTextSize(15f);
            tv.setPadding(0, 6, 0, 6);
            if (ing.isBranded()) {
                tv.setTextColor(brandedColor);
                tv.setTypeface(tv.getTypeface(), Typeface.BOLD);
            } else {
                tv.setTextColor(normalColor);
            }
            binding.containerIngredients.addView(tv);
        }
    }

    private void renderSteps(Recipe recipe) {
        binding.containerSteps.removeAllViews();
        List<PreparationStep> steps = new ArrayList<>(recipe.getSteps());
        steps.sort((a, b) -> Integer.compare(a.getOrder(), b.getOrder()));

        int pad = Math.round(12 * getResources().getDisplayMetrics().density);
        int marginBottom = Math.round(10 * getResources().getDisplayMetrics().density);

        for (int i = 0; i < steps.size(); i++) {
            PreparationStep step = steps.get(i);
            MaterialCardView card = new MaterialCardView(requireContext());
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cardLp.bottomMargin = marginBottom;
            card.setLayoutParams(cardLp);
            card.setRadius(12 * getResources().getDisplayMetrics().density);
            card.setCardElevation(0f);
            card.setStrokeWidth(1);
            card.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.md_theme_outline));

            LinearLayout inner = new LinearLayout(requireContext());
            inner.setOrientation(LinearLayout.VERTICAL);
            inner.setPadding(pad, pad, pad, pad);

            TextView tvHeader = new TextView(requireContext());
            int stepNum = step.getOrder() > 0 ? step.getOrder() : (i + 1);
            String title = !TextUtils.isEmpty(step.getTitle()) ? step.getTitle() : ("Korak " + stepNum);
            tvHeader.setText("Korak " + stepNum + " — " + title);
            tvHeader.setTextSize(16f);
            tvHeader.setTypeface(null, Typeface.BOLD);
            inner.addView(tvHeader);

            String meta = "Tip pripreme: " + (step.getPrepType() != null ? step.getPrepType() : "Ostalo");
            if (step.getDurationMinutes() != null && step.getDurationMinutes() > 0) {
                meta += " • Trajanje: " + step.getDurationMinutes() + " min";
            }
            TextView tvMeta = new TextView(requireContext());
            tvMeta.setText(meta);
            tvMeta.setTextSize(13f);
            tvMeta.setTextColor(ContextCompat.getColor(requireContext(), R.color.md_theme_primary));
            tvMeta.setPadding(0, 4, 0, 6);
            inner.addView(tvMeta);

            TextView tvDesc = new TextView(requireContext());
            tvDesc.setText(step.getDescription());
            tvDesc.setTextSize(15f);
            inner.addView(tvDesc);

            if (!step.getImageUrls().isEmpty()) {
                LinearLayout photosRow = new LinearLayout(requireContext());
                photosRow.setOrientation(LinearLayout.HORIZONTAL);
                photosRow.setPadding(0, 10, 0, 0);
                int imgSize = Math.round(96 * getResources().getDisplayMetrics().density);
                int imgMargin = Math.round(8 * getResources().getDisplayMetrics().density);
                for (String url : step.getImageUrls()) {
                    ImageView iv = new ImageView(requireContext());
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(imgSize, imgSize);
                    lp.setMarginEnd(imgMargin);
                    iv.setLayoutParams(lp);
                    iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    ImageUtils.loadImage(iv, url, R.drawable.ic_recipe_placeholder);
                    photosRow.addView(iv);
                }
                inner.addView(photosRow);
            }

            card.addView(inner);
            binding.containerSteps.addView(card);
        }
    }

    private void loadModifications(String originalId) {
        recipeRepository.getModificationsForRecipe(originalId, new ResultCallback<List<Recipe>>() {
            @Override
            public void onSuccess(List<Recipe> mods) {
                if (!isAdded() || binding == null) return;
                binding.containerModifications.removeAllViews();
                if (mods == null || mods.isEmpty()) {
                    binding.layoutModificationsSection.setVisibility(View.GONE);
                    return;
                }
                binding.layoutModificationsSection.setVisibility(View.VISIBLE);
                int pad = Math.round(12 * getResources().getDisplayMetrics().density);
                int margin = Math.round(8 * getResources().getDisplayMetrics().density);

                for (Recipe mod : mods) {
                    MaterialCardView card = new MaterialCardView(requireContext());
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.bottomMargin = margin;
                    card.setLayoutParams(lp);
                    card.setRadius(10 * getResources().getDisplayMetrics().density);
                    card.setStrokeWidth(1);
                    card.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.md_theme_outline));

                    LinearLayout row = new LinearLayout(requireContext());
                    row.setOrientation(LinearLayout.VERTICAL);
                    row.setPadding(pad, pad, pad, pad);

                    TextView tvTitle = new TextView(requireContext());
                    tvTitle.setText(mod.getTitle());
                    tvTitle.setTypeface(null, Typeface.BOLD);
                    tvTitle.setTextSize(15f);
                    row.addView(tvTitle);

                    TextView tvSub = new TextView(requireContext());
                    String note = !TextUtils.isEmpty(mod.getModificationExplanation())
                            ? " • " + mod.getModificationExplanation() : "";
                    tvSub.setText("Autor: @" + mod.getAuthorUsername() + note);
                    tvSub.setTextSize(13f);
                    tvSub.setTextColor(ContextCompat.getColor(requireContext(), R.color.md_theme_onSurfaceVariant));
                    row.addView(tvSub);

                    card.addView(row);
                    card.setOnClickListener(v -> {
                        Bundle args = new Bundle();
                        args.putString("recipeId", mod.getId());
                        Navigation.findNavController(v).navigate(R.id.recipeDetailFragment, args);
                    });
                    binding.containerModifications.addView(card);
                }
            }

            @Override
            public void onError(String message) {}
        });
    }

    private void toggleFavorite(Recipe recipe, boolean currentlyFavorite) {
        User current = sessionViewModel.getCurrentUser().getValue();
        if (current == null) {
            Toast.makeText(requireContext(), "Prijavite se da biste označili omiljeni recept.", Toast.LENGTH_SHORT).show();
            return;
        }
        boolean next = !currentlyFavorite;
        userRepository.setFavoriteRecipe(current.getUid(), recipe.getId(), next, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                if (!isAdded()) return;
                List<String> updated = new ArrayList<>(current.getFavoriteRecipeIds());
                if (next) {
                    if (!updated.contains(recipe.getId())) updated.add(recipe.getId());
                } else {
                    updated.remove(recipe.getId());
                }
                current.setFavoriteRecipeIds(updated);
                sessionViewModel.setCurrentUser(current);
                Toast.makeText(requireContext(),
                        next ? "Dodato u omiljene." : "Uklonjeno iz omiljenih.",
                        Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String message) {
                if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void confirmDeleteRecipe(Recipe recipe) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Brisanje recepta")
                .setMessage("Da li ste sigurni da želite trajno da obrišete recept \"" + recipe.getTitle() + "\"?")
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton("Obriši", (d, w) ->
                        recipeRepository.deleteRecipe(recipe, new ResultCallback<Void>() {
                            @Override
                            public void onSuccess(Void data) {
                                if (!isAdded() || binding == null) return;
                                Toast.makeText(requireContext(), "Recept je obrisan.", Toast.LENGTH_SHORT).show();
                                sessionViewModel.refreshSession();
                                Navigation.findNavController(binding.getRoot()).navigateUp();
                            }

                            @Override
                            public void onError(String message) {
                                if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                            }
                        }))
                .show();
    }

    private void openVideo(String videoUrl) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(videoUrl));
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Nije moguće otvoriti video: " + videoUrl, Toast.LENGTH_SHORT).show();
        }
    }

    private void addInfoChip(ViewGroup group, @Nullable String text) {
        if (TextUtils.isEmpty(text)) return;
        Chip chip = new Chip(requireContext());
        chip.setText(text);
        chip.setClickable(false);
        group.addView(chip);
    }

    private String buildOriginText(Recipe r) {
        List<String> parts = new ArrayList<>();
        if (!TextUtils.isEmpty(r.getOriginCity())) parts.add(r.getOriginCity());
        if (!TextUtils.isEmpty(r.getOriginRegion())) parts.add(r.getOriginRegion());
        if (!TextUtils.isEmpty(r.getOriginCountry())) parts.add(r.getOriginCountry());
        if (!parts.isEmpty()) return "Poreklo: " + TextUtils.join(", ", parts);
        if (!TextUtils.isEmpty(r.getAuthorRegion())) return "Region autora: " + r.getAuthorRegion();
        return "";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
