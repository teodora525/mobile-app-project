package com.example.recipeapp.ui.recipe.cooking;

import android.content.Context;
import android.graphics.Typeface;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.example.recipeapp.R;
import com.example.recipeapp.core.config.DemoConfig;
import com.example.recipeapp.core.notification.NotificationHelper;
import com.example.recipeapp.core.util.ImageUtils;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.repository.RecipeRepository;
import com.example.recipeapp.databinding.FragmentCookingModeBinding;
import com.example.recipeapp.databinding.ItemCookingIngredientsPageBinding;
import com.example.recipeapp.databinding.ItemCookingStepPageBinding;
import com.example.recipeapp.domain.model.PreparationStep;
import com.example.recipeapp.domain.model.Recipe;
import com.example.recipeapp.domain.model.RecipeIngredient;
import com.example.recipeapp.domain.model.User;
import com.example.recipeapp.domain.usecase.RecipeScalingCalculator;
import com.example.recipeapp.ui.auth.SessionViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Režim kuvanja (tačke 14, 14.1, 14.2):
 * - Početna strana sa namirnicama i skaliranim količinama, zatim korak po korak krupnim fontom
 * - Swipe navigacija (ViewPager2) + Proximity senzor (kratko -> sledeći, zadržavanje > 3s -> prethodni)
 * - Tajmer po koraku sa sistemskom notifikacijom (sačuvanom u bazi) i zvučnim signalom
 * - Dijalog potvrde pri napuštanju pre kraja recepta
 */
public class CookingModeFragment extends Fragment implements SensorEventListener {
    private static final long PROXIMITY_HOLD_BACK_MS = 3000L;
    private static final long PROXIMITY_MIN_GESTURE_MS = 80L;

    private FragmentCookingModeBinding binding;
    private SessionViewModel sessionViewModel;
    private final RecipeRepository recipeRepository = new RecipeRepository();

    private String recipeId;
    private int scaledServings = 4;
    @Nullable
    private Recipe recipe;
    private List<PreparationStep> sortedSteps = new ArrayList<>();
    private CookingPagerAdapter pagerAdapter;

    // Proximity sensor state
    @Nullable
    private SensorManager sensorManager;
    @Nullable
    private Sensor proximitySensor;
    private boolean proximityEnabled = true;
    private boolean isHandNear = false;
    private boolean longHoldTriggered = false;
    private long nearStartTime = 0L;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable longHoldRunnable = () -> {
        if (isHandNear && proximityEnabled && isAdded() && binding != null) {
            longHoldTriggered = true;
            vibrateShort();
            goToPreviousPage();
            Toast.makeText(requireContext(), "Proximity (>3s): Prethodni korak", Toast.LENGTH_SHORT).show();
        }
    };

    // Active step timers keyed by step index (0..N-1)
    private final Map<Integer, CountDownTimer> activeTimers = new HashMap<>();
    private final Map<Integer, Long> remainingMillisByStep = new HashMap<>();
    private final Map<Integer, Boolean> runningStateByStep = new HashMap<>();
    @Nullable
    private Ringtone activeRingtone;

    private boolean finishedNaturally = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentCookingModeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        sessionViewModel = new ViewModelProvider(requireActivity()).get(SessionViewModel.class);

        if (getArguments() != null) {
            recipeId = getArguments().getString("recipeId", "");
            scaledServings = getArguments().getInt("scaledServings", 4);
        }

        // Drži ekran upaljenim dok korisnik kuva
        requireActivity().getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        // Inicijalizacija proximity senzora
        sensorManager = (SensorManager) requireContext().getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager != null) {
            proximitySensor = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY);
        }
        if (proximitySensor == null) {
            proximityEnabled = false;
            binding.switchProximity.setChecked(false);
            binding.switchProximity.setEnabled(false);
            binding.tvProximityStatus.setText("Proximity senzor nije dostupan na uređaju • Koristite swipe pokret");
        }

        binding.switchProximity.setOnCheckedChangeListener((btn, checked) -> {
            proximityEnabled = checked;
            binding.tvProximityStatus.setText(checked
                    ? "Proximity senzor: kratko = sledeći, >3s = prethodni • Swipe uključen"
                    : "Proximity senzor pauziran • Koristite swipe ili dugmad");
        });

        binding.btnPrevStep.setOnClickListener(v -> goToPreviousPage());
        binding.btnNextStep.setOnClickListener(v -> {
            if (pagerAdapter == null) return;
            int current = binding.viewPagerCooking.getCurrentItem();
            if (current >= pagerAdapter.getItemCount() - 1) {
                finishedNaturally = true;
                Toast.makeText(requireContext(), "Prijatno! Završili ste pripremu recepta.", Toast.LENGTH_LONG).show();
                Navigation.findNavController(binding.getRoot()).navigateUp();
            } else {
                goToNextPage();
            }
        });
        binding.btnExitCooking.setOnClickListener(v -> handleExitAttempt());

        // Presretanje sistemskog Back dugmeta radi potvrde izlaza pre kraja
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        handleExitAttempt();
                    }
                });

        loadRecipe();
    }

    private void loadRecipe() {
        recipeRepository.getRecipeById(recipeId, new ResultCallback<Recipe>() {
            @Override
            public void onSuccess(Recipe data) {
                if (!isAdded() || binding == null) return;
                recipe = data;
                sortedSteps = new ArrayList<>(data.getSteps());
                sortedSteps.sort((a, b) -> Integer.compare(a.getOrder(), b.getOrder()));

                binding.tvCookingRecipeTitle.setText(data.getTitle());
                pagerAdapter = new CookingPagerAdapter();
                binding.viewPagerCooking.setAdapter(pagerAdapter);
                binding.viewPagerCooking.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
                    @Override
                    public void onPageSelected(int position) {
                        updateHeaderForPage(position);
                    }
                });
                updateHeaderForPage(0);
            }

            @Override
            public void onError(String message) {
                if (!isAdded() || binding == null) return;
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                Navigation.findNavController(binding.getRoot()).navigateUp();
            }
        });
    }

    private void updateHeaderForPage(int position) {
        if (binding == null || pagerAdapter == null) return;
        int totalPages = pagerAdapter.getItemCount();
        binding.progressSteps.setMax(Math.max(1, totalPages - 1));
        binding.progressSteps.setProgress(position);

        if (position == 0) {
            binding.tvStepCounter.setText("Pregled potrebnih namirnica (" + sortedSteps.size() + " koraka)");
            binding.btnPrevStep.setEnabled(false);
            binding.btnNextStep.setText("Započni korake →");
        } else {
            binding.tvStepCounter.setText("Korak " + position + " od " + sortedSteps.size());
            binding.btnPrevStep.setEnabled(true);
            if (position == totalPages - 1) {
                binding.btnNextStep.setText("Završi kuvanje ✓");
            } else {
                binding.btnNextStep.setText("Sledeći →");
            }
        }
    }

    private void goToNextPage() {
        if (binding == null || pagerAdapter == null) return;
        int cur = binding.viewPagerCooking.getCurrentItem();
        if (cur < pagerAdapter.getItemCount() - 1) {
            binding.viewPagerCooking.setCurrentItem(cur + 1, true);
        }
    }

    private void goToPreviousPage() {
        if (binding == null) return;
        int cur = binding.viewPagerCooking.getCurrentItem();
        if (cur > 0) {
            binding.viewPagerCooking.setCurrentItem(cur - 1, true);
        }
    }

    private void handleExitAttempt() {
        if (binding == null) return;
        boolean onLastStep = pagerAdapter != null
                && binding.viewPagerCooking.getCurrentItem() >= pagerAdapter.getItemCount() - 1;
        if (finishedNaturally || onLastStep) {
            Navigation.findNavController(binding.getRoot()).navigateUp();
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Napustiti režim kuvanja?")
                .setMessage("Niste još došli do kraja recepta. Da li ste sigurni da želite da napustite režim kuvanja?")
                .setNegativeButton("Nastavi kuvanje", null)
                .setPositiveButton("Napusti", (d, w) -> {
                    if (binding != null) {
                        Navigation.findNavController(binding.getRoot()).navigateUp();
                    }
                })
                .show();
    }

    // --- Proximity Sensor (14.1) ---

    @Override
    public void onResume() {
        super.onResume();
        if (sensorManager != null && proximitySensor != null) {
            sensorManager.registerListener(this, proximitySensor, SensorManager.SENSOR_DELAY_NORMAL);
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
        mainHandler.removeCallbacks(longHoldRunnable);
        isHandNear = false;
        longHoldTriggered = false;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (!proximityEnabled || event.sensor.getType() != Sensor.TYPE_PROXIMITY || proximitySensor == null) {
            return;
        }
        float distance = event.values[0];
        float threshold = Math.min(proximitySensor.getMaximumRange(), 5f);
        boolean nearNow = distance < threshold;

        if (nearNow && !isHandNear) {
            // Ruka se približila senzoru
            isHandNear = true;
            longHoldTriggered = false;
            nearStartTime = System.currentTimeMillis();
            mainHandler.removeCallbacks(longHoldRunnable);
            mainHandler.postDelayed(longHoldRunnable, PROXIMITY_HOLD_BACK_MS);
        } else if (!nearNow && isHandNear) {
            // Ruka se udaljila od senzora
            isHandNear = false;
            mainHandler.removeCallbacks(longHoldRunnable);
            long heldDuration = System.currentTimeMillis() - nearStartTime;
            if (!longHoldTriggered && heldDuration >= PROXIMITY_MIN_GESTURE_MS) {
                vibrateShort();
                goToNextPage();
                if (isAdded()) {
                    Toast.makeText(requireContext(), "Proximity: Sledeći korak", Toast.LENGTH_SHORT).show();
                }
            }
            longHoldTriggered = false;
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    // --- Timer Helpers (14.2) ---

    private void startOrPauseTimer(int stepIndex, PreparationStep step, ItemCookingStepPageBinding stepBinding) {
        boolean running = Boolean.TRUE.equals(runningStateByStep.get(stepIndex));
        if (running) {
            CountDownTimer existing = activeTimers.remove(stepIndex);
            if (existing != null) existing.cancel();
            runningStateByStep.put(stepIndex, false);
            stepBinding.btnTimerStartPause.setText("Nastavi tajmer");
            return;
        }

        long initialMs = DemoConfig.recipeMinutesToMillis(requireContext(), step.getDurationMinutes());
        Long storedRemaining = remainingMillisByStep.get(stepIndex);
        long startMs = (storedRemaining != null && storedRemaining > 0) ? storedRemaining : initialMs;

        runningStateByStep.put(stepIndex, true);
        stepBinding.btnTimerStartPause.setText("Pauziraj");

        CountDownTimer timer = new CountDownTimer(startMs, 250L) {
            @Override
            public void onTick(long millisUntilFinished) {
                remainingMillisByStep.put(stepIndex, millisUntilFinished);
                stepBinding.tvTimerRemaining.setText(formatDuration(millisUntilFinished));
            }

            @Override
            public void onFinish() {
                activeTimers.remove(stepIndex);
                remainingMillisByStep.put(stepIndex, 0L);
                runningStateByStep.put(stepIndex, false);
                stepBinding.tvTimerRemaining.setText("00:00");
                stepBinding.btnTimerStartPause.setText("Pokreni ponovo");
                onStepTimerFinished(stepIndex, step);
            }
        };
        activeTimers.put(stepIndex, timer);
        timer.start();
    }

    private void resetTimer(int stepIndex, PreparationStep step, ItemCookingStepPageBinding stepBinding) {
        CountDownTimer existing = activeTimers.remove(stepIndex);
        if (existing != null) existing.cancel();
        runningStateByStep.put(stepIndex, false);
        long initialMs = DemoConfig.recipeMinutesToMillis(requireContext(), step.getDurationMinutes());
        remainingMillisByStep.put(stepIndex, initialMs);
        stepBinding.tvTimerRemaining.setText(formatDuration(initialMs));
        stepBinding.btnTimerStartPause.setText("Pokreni tajmer");
        stopAlarmSound();
    }

    private void onStepTimerFinished(int stepIndex, PreparationStep step) {
        if (!isAdded()) return;
        playAlarmSoundAndVibrate();

        User currentUser = sessionViewModel.getCurrentUser().getValue();
        String uid = currentUser != null ? currentUser.getUid() : null;
        String recipeTitle = recipe != null ? recipe.getTitle() : "Recept";
        String stepTitle = !TextUtils.isEmpty(step.getTitle()) ? step.getTitle() : ("Korak " + (stepIndex + 1));

        NotificationHelper.sendAndPersist(
                requireContext(),
                uid,
                NotificationHelper.CHANNEL_TIMERS,
                NotificationHelper.TYPE_COOKING_TIMER,
                "Tajmer je istekao!",
                recipeTitle + " — završen korak: " + stepTitle,
                recipeId,
                true
        );

        Toast.makeText(requireContext(), "Tajmer završen: " + stepTitle, Toast.LENGTH_LONG).show();
    }

    private void playAlarmSoundAndVibrate() {
        vibrateShort();
        try {
            stopAlarmSound();
            Uri alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (alarmUri == null) {
                alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            }
            activeRingtone = RingtoneManager.getRingtone(requireContext(), alarmUri);
            if (activeRingtone != null) {
                activeRingtone.play();
                // Automatski zaustavi zvuk posle 4 sekunde da ne zvoni beskonačno
                mainHandler.postDelayed(this::stopAlarmSound, 4000L);
            }
        } catch (Exception e) {
            try {
                ToneGenerator tg = new ToneGenerator(AudioManager.STREAM_ALARM, 90);
                tg.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 1200);
            } catch (Exception ignored) {
            }
        }
    }

    private void stopAlarmSound() {
        if (activeRingtone != null && activeRingtone.isPlaying()) {
            activeRingtone.stop();
        }
        activeRingtone = null;
    }

    private void vibrateShort() {
        try {
            Vibrator v = (Vibrator) requireContext().getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v.vibrate(VibrationEffect.createOneShot(180, VibrationEffect.DEFAULT_AMPLITUDE));
                } else {
                    v.vibrate(180);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static String formatDuration(long millis) {
        long totalSec = (millis + 999L) / 1000L;
        long mins = totalSec / 60L;
        long secs = totalSec % 60L;
        return String.format(Locale.getDefault(), "%02d:%02d", mins, secs);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        requireActivity().getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        for (CountDownTimer t : activeTimers.values()) {
            t.cancel();
        }
        activeTimers.clear();
        stopAlarmSound();
        mainHandler.removeCallbacksAndMessages(null);
        binding = null;
    }

    // --- ViewPager2 Adapter: Page 0 = Ingredients, Pages 1..N = Steps ---

    private class CookingPagerAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private static final int TYPE_INGREDIENTS = 0;
        private static final int TYPE_STEP = 1;

        @Override
        public int getItemViewType(int position) {
            return position == 0 ? TYPE_INGREDIENTS : TYPE_STEP;
        }

        @Override
        public int getItemCount() {
            return 1 + sortedSteps.size();
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            LayoutInflater inflater = LayoutInflater.from(parent.getContext());
            if (viewType == TYPE_INGREDIENTS) {
                return new IngredientsVH(ItemCookingIngredientsPageBinding.inflate(inflater, parent, false));
            }
            return new StepVH(ItemCookingStepPageBinding.inflate(inflater, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            if (holder instanceof IngredientsVH && recipe != null) {
                bindIngredientsPage((IngredientsVH) holder);
            } else if (holder instanceof StepVH) {
                bindStepPage((StepVH) holder, position - 1);
            }
        }

        private void bindIngredientsPage(IngredientsVH vh) {
            ItemCookingIngredientsPageBinding b = vh.binding;
            b.tvCookingServingsInfo.setText("Skalirano za " + scaledServings + " osobe");
            b.containerCookingIngredients.removeAllViews();

            int brandedColor = ContextCompat.getColor(requireContext(), R.color.branded_ingredient_text);
            int normalColor = ContextCompat.getColor(requireContext(), R.color.md_theme_onSurface);
            int baseServings = recipe != null ? Math.max(1, recipe.getServings()) : 1;

            if (recipe != null) {
                for (RecipeIngredient ing : recipe.getIngredients()) {
                    TextView tv = new TextView(requireContext());
                    tv.setText("• " + RecipeScalingCalculator.formatIngredientDisplay(ing, baseServings, scaledServings));
                    tv.setTextSize(19f);
                    tv.setPadding(0, 10, 0, 10);
                    if (ing.isBranded()) {
                        tv.setTextColor(brandedColor);
                        tv.setTypeface(null, Typeface.BOLD);
                    } else {
                        tv.setTextColor(normalColor);
                    }
                    b.containerCookingIngredients.addView(tv);
                }
            }
        }

        private void bindStepPage(StepVH vh, int stepIndex) {
            PreparationStep step = sortedSteps.get(stepIndex);
            ItemCookingStepPageBinding b = vh.binding;

            String badge = "Korak " + (stepIndex + 1) + " • " + (step.getPrepType() != null ? step.getPrepType() : "Ostalo");
            if (step.getDurationMinutes() != null && step.getDurationMinutes() > 0) {
                badge += " • " + step.getDurationMinutes() + " min";
            }
            b.tvStepBadge.setText(badge);
            b.tvStepTitle.setText(!TextUtils.isEmpty(step.getTitle()) ? step.getTitle() : ("Korak " + (stepIndex + 1)));
            b.tvStepDescription.setText(step.getDescription());

            // Fotografije koraka
            b.containerStepPhotos.removeAllViews();
            if (!step.getImageUrls().isEmpty()) {
                b.scrollStepPhotos.setVisibility(View.VISIBLE);
                int size = Math.round(140 * getResources().getDisplayMetrics().density);
                int margin = Math.round(8 * getResources().getDisplayMetrics().density);
                for (String url : step.getImageUrls()) {
                    ImageView iv = new ImageView(requireContext());
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
                    lp.setMarginEnd(margin);
                    iv.setLayoutParams(lp);
                    iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    ImageUtils.loadImage(iv, url, R.drawable.ic_recipe_placeholder);
                    b.containerStepPhotos.addView(iv);
                }
            } else {
                b.scrollStepPhotos.setVisibility(View.GONE);
            }

            // Tajmer (14.2)
            if (step.getDurationMinutes() != null && step.getDurationMinutes() > 0) {
                b.cardStepTimer.setVisibility(View.VISIBLE);
                boolean demoFast = DemoConfig.isFastTimeEnabled(requireContext());
                b.tvTimerModeNote.setText(demoFast
                        ? "Demo režim za odbranu: 1 min = 1 sek (" + step.getDurationMinutes() + "s)"
                        : "Trajanje koraka: " + step.getDurationMinutes() + " min");

                long initialMs = DemoConfig.recipeMinutesToMillis(requireContext(), step.getDurationMinutes());
                long displayMs = remainingMillisByStep.containsKey(stepIndex)
                        ? remainingMillisByStep.get(stepIndex) : initialMs;
                b.tvTimerRemaining.setText(formatDuration(displayMs));

                boolean isRunning = Boolean.TRUE.equals(runningStateByStep.get(stepIndex));
                b.btnTimerStartPause.setText(isRunning ? "Pauziraj" : "Pokreni tajmer");

                b.btnTimerStartPause.setOnClickListener(v -> startOrPauseTimer(stepIndex, step, b));
                b.btnTimerReset.setOnClickListener(v -> resetTimer(stepIndex, step, b));
            } else {
                b.cardStepTimer.setVisibility(View.GONE);
            }
        }
    }

    private static class IngredientsVH extends RecyclerView.ViewHolder {
        final ItemCookingIngredientsPageBinding binding;

        IngredientsVH(ItemCookingIngredientsPageBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    private static class StepVH extends RecyclerView.ViewHolder {
        final ItemCookingStepPageBinding binding;

        StepVH(ItemCookingStepPageBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
