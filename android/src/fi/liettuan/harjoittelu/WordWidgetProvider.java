package fi.liettuan.harjoittelu;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

import java.util.Calendar;

public class WordWidgetProvider extends AppWidgetProvider {
    private static final String[][] WORDS = {
        {"Labas!", "Hei!"}, {"Ačiū", "Kiitos"}, {"Prašau", "Ole hyvä"},
        {"Kaip sekasi?", "Mitä kuuluu?"}, {"Gerai", "Hyvin"},
        {"Iki pasimatymo!", "Näkemiin!"}, {"Labas rytas", "Hyvää huomenta"},
        {"Labas vakaras", "Hyvää iltaa"}, {"Labanakt", "Hyvää yötä"},
        {"Atsiprašau", "Anteeksi"}, {"Taip", "Kyllä"}, {"Ne", "Ei"},
        {"Vanduo", "Vesi"}, {"Kava", "Kahvi"}, {"Duona", "Leipä"},
        {"Namai", "Koti"}, {"Draugas", "Ystävä"}, {"Šeima", "Perhe"},
        {"Miestas", "Kaupunki"}, {"Kelionė", "Matka"}, {"Saulė", "Aurinko"},
        {"Mėnulis", "Kuu"}, {"Jūra", "Meri"}, {"Miškas", "Metsä"},
        {"Knyga", "Kirja"}, {"Mokykla", "Koulu"}, {"Darbas", "Työ"},
        {"Laikas", "Aika"}, {"Diena", "Päivä"}, {"Naktis", "Yö"}
    };

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        int day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR);
        String[] word = WORDS[day % WORDS.length];
        for (int id : ids) {
            RemoteViews views = new RemoteViews(context.getPackageName(),
                context.getResources().getIdentifier("word_widget", "layout", context.getPackageName()));
            views.setTextViewText(
                context.getResources().getIdentifier("widget_word", "id", context.getPackageName()), word[0]);
            views.setTextViewText(
                context.getResources().getIdentifier("widget_translation", "id", context.getPackageName()), word[1]);
            Intent intent = new Intent(context, MainActivity.class);
            PendingIntent pending = PendingIntent.getActivity(context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            views.setOnClickPendingIntent(
                context.getResources().getIdentifier("widget_root", "id", context.getPackageName()), pending);
            manager.updateAppWidget(id, views);
        }
    }
}
