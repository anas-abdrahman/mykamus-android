package com.mynasmah.mykamus.utils.searchView.util;

import android.animation.Animator;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.TimeInterpolator;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * Minimal replacement for com.bartoszlipinski:viewpropertyobjectanimator, which is unmaintained
 * and still depends on the pre-AndroidX support library. Only the calls MenuView needs are
 * implemented; each target value is animated from the view's current value.
 */
public final class ViewPropertyObjectAnimator {

    private final View view;
    private final List<PropertyValuesHolder> properties = new ArrayList<>();
    private final List<Animator.AnimatorListener> listeners = new ArrayList<>();
    private long duration = -1;
    private TimeInterpolator interpolator;

    private ViewPropertyObjectAnimator(View view) {
        this.view = view;
    }

    public static ViewPropertyObjectAnimator animate(View view) {
        return new ViewPropertyObjectAnimator(view);
    }

    public ViewPropertyObjectAnimator alpha(float value) {
        properties.add(PropertyValuesHolder.ofFloat(View.ALPHA, value));
        return this;
    }

    public ViewPropertyObjectAnimator scaleX(float value) {
        properties.add(PropertyValuesHolder.ofFloat(View.SCALE_X, value));
        return this;
    }

    public ViewPropertyObjectAnimator scaleY(float value) {
        properties.add(PropertyValuesHolder.ofFloat(View.SCALE_Y, value));
        return this;
    }

    public ViewPropertyObjectAnimator translationX(float value) {
        properties.add(PropertyValuesHolder.ofFloat(View.TRANSLATION_X, value));
        return this;
    }

    public ViewPropertyObjectAnimator translationXBy(float delta) {
        properties.add(PropertyValuesHolder.ofFloat(View.TRANSLATION_X, view.getTranslationX() + delta));
        return this;
    }

    public ViewPropertyObjectAnimator setDuration(long duration) {
        this.duration = duration;
        return this;
    }

    public ViewPropertyObjectAnimator setInterpolator(TimeInterpolator interpolator) {
        this.interpolator = interpolator;
        return this;
    }

    public ViewPropertyObjectAnimator addListener(Animator.AnimatorListener listener) {
        listeners.add(listener);
        return this;
    }

    public ObjectAnimator get() {
        ObjectAnimator animator = ObjectAnimator.ofPropertyValuesHolder(
                view, properties.toArray(new PropertyValuesHolder[0]));
        if (duration >= 0) animator.setDuration(duration);
        if (interpolator != null) animator.setInterpolator(interpolator);
        for (Animator.AnimatorListener listener : listeners) animator.addListener(listener);
        return animator;
    }
}
