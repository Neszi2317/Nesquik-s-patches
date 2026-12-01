package local.reddit.filter;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Fragment;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.widget.EditText;
import android.widget.Toast;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Reader;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@SuppressWarnings("deprecation")
public final class HiddenPosts {
    private static final String STORE = "nesquik_reddit_hidden_posts";
    private static final String IDS = "ids";
    private static final int MAX_IDS = 50_000;
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static volatile Context context;
    private static SharedPreferences preferences;
    private static volatile Set<String> ids = Collections.emptySet();

    private HiddenPosts() {}

    static synchronized void initialize(Context app) {
        if (context != null || app == null) return;
        preferences = app.getSharedPreferences(STORE, Context.MODE_PRIVATE);
        ids = Collections.unmodifiableSet(new HashSet<>(preferences.getStringSet(IDS, Collections.emptySet())));
        context = app;
    }

    static boolean hasEntries() {
        return !ids.isEmpty();
    }

    static Set<String> snapshot() {
        return ids;
    }

    static boolean matches(String canonicalId) {
        return canonicalId != null && ids.contains(canonicalId);
    }

    static void hide(String id) {
        IO.execute(() -> {
            try {
                edit(Collections.singleton(id), Collections.emptySet());
                postToast(french() ? "Publication masquée" : "Post hidden");
            } catch (IOException | IllegalArgumentException error) {
                postToast(french() ? "Impossible de masquer la publication" : "Could not hide the post");
            }
        });
    }

    static boolean french() {
        Context app = context;
        return app != null && "fr".equals(app.getResources().getConfiguration().getLocales().get(0).getLanguage());
    }

    private static synchronized void edit(Set<String> add, Set<String> remove) throws IOException {
        Set<String> next = new HashSet<>(ids);
        next.removeAll(remove);
        next.addAll(add);
        if (next.size() > MAX_IDS) throw new IllegalArgumentException("La limite de 50 000 identifiants est atteinte.");
        if (next.equals(ids)) return;
        if (preferences == null || !preferences.edit().putStringSet(IDS, next).commit()) {
            throw new IOException("Écriture locale impossible.");
        }
        ids = Collections.unmodifiableSet(next);
        new Handler(Looper.getMainLooper()).post(PermanentHideUi::invalidate);
    }

    static void showSettings(Context settingsContext) {
        Activity activity = RedditContentFilter.activity(settingsContext);
        if (activity == null) return;
        initialize(activity.getApplicationContext());
        new AlertDialog.Builder(activity)
            .setTitle("Publications masquées (" + ids.size() + ")")
            .setItems(new String[]{"Consulter ou modifier la liste", "Importer un fichier .txt", "Exporter un fichier .txt"},
                (dialog, selected) -> {
                    if (selected == 0) showEditor(activity);
                    else openFile(activity, selected == 2);
                })
            .setNegativeButton("Fermer", null)
            .show();
    }

    private static String serialize(Set<String> posts) {
        return String.join("\n", new TreeSet<>(posts));
    }

    private static void showEditor(Activity activity) {
        Set<String> baseline = ids;
        EditText input = new EditText(activity);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setMinLines(6);
        input.setMaxLines(12);
        input.setText(serialize(baseline));
        AlertDialog dialog = new AlertDialog.Builder(activity)
            .setTitle("Publications masquées")
            .setMessage("Un identifiant par ligne. Efface une ligne pour rendre la publication à nouveau visible.")
            .setView(input)
            .setPositiveButton("Enregistrer", null)
            .setNegativeButton("Annuler", null)
            .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String text = input.getText().toString();
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            IO.execute(() -> {
                try {
                    Set<String> edited = HiddenPostIds.parse(text);
                    Set<String> removed = new HashSet<>(baseline);
                    removed.removeAll(edited);
                    edited.removeAll(baseline);
                    edit(edited, removed);
                    activity.runOnUiThread(dialog::dismiss);
                    postToast("Liste enregistrée");
                } catch (IOException | IllegalArgumentException error) {
                    activity.runOnUiThread(() -> {
                        input.setError(error.getMessage());
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                    });
                }
            });
        }));
        dialog.show();
    }

    private static void openFile(Activity activity, boolean export) {
        if (activity.getFragmentManager().findFragmentByTag(STORE) != null) return;
        FileDialog fragment = new FileDialog();
        Bundle args = new Bundle();
        args.putBoolean("export", export);
        fragment.setArguments(args);
        activity.getFragmentManager().beginTransaction().add(fragment, STORE).commit();
    }

    public static final class FileDialog extends Fragment {
        private static final int REQUEST = 7420;

        @Override public void onCreate(Bundle saved) {
            super.onCreate(saved);
            if (saved != null) return;
            boolean export = getArguments().getBoolean("export");
            Intent intent = new Intent(export ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType(export ? "text/plain" : "text/*");
            intent.putExtra(Intent.EXTRA_LOCAL_ONLY, true);
            if (export) intent.putExtra(Intent.EXTRA_TITLE, "reddit-publications-masquees.txt");
            try {
                startActivityForResult(intent, REQUEST);
            } catch (ActivityNotFoundException error) {
                postToast("Sélecteur de fichiers indisponible");
                remove();
            }
        }

        @Override public void onActivityResult(int request, int result, Intent data) {
            super.onActivityResult(request, result, data);
            if (request != REQUEST) return;
            if (result == Activity.RESULT_OK && data != null && data.getData() != null && getActivity() != null) {
                initialize(getActivity().getApplicationContext());
                Uri uri = data.getData();
                boolean export = getArguments().getBoolean("export");
                IO.execute(() -> transfer(uri, export));
            }
            remove();
        }

        private void remove() {
            if (getFragmentManager() != null) getFragmentManager().beginTransaction().remove(this).commitAllowingStateLoss();
        }
    }

    private static void transfer(Uri uri, boolean export) {
        try {
            if (export) {
                try (OutputStream output = context.getContentResolver().openOutputStream(uri, "wt")) {
                    if (output == null) throw new IOException("Fichier inaccessible.");
                    output.write(serialize(ids).getBytes(StandardCharsets.UTF_8));
                }
            } else {
                try (InputStream input = context.getContentResolver().openInputStream(uri)) {
                    if (input == null) throw new IOException("Fichier inaccessible.");
                    Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8.newDecoder()
                        .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT));
                    StringBuilder text = new StringBuilder();
                    char[] buffer = new char[8192];
                    for (int count; (count = reader.read(buffer)) != -1;) {
                        if (text.length() + count > 2_000_000) throw new IOException("Liste trop volumineuse.");
                        text.append(buffer, 0, count);
                    }
                    edit(HiddenPostIds.parse(text.toString()), Collections.emptySet());
                }
            }
            postToast(export ? "Liste exportée" : "Identifiants importés");
        } catch (IOException | IllegalArgumentException | SecurityException error) {
            postToast("Opération impossible. " + error.getMessage());
        }
    }

    private static void postToast(String message) {
        Context app = context;
        if (app != null) new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(app, message, Toast.LENGTH_SHORT).show());
    }
}
