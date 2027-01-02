package androidx.appcompat.app;

public class AppCompatActivity extends androidx.fragment.app.FragmentActivity {
  public boolean onSupportNavigateUp() {
    return false;
  }

  public androidx.fragment.app.FragmentManager getSupportFragmentManager() {
    throw new AssertionError();
  }

  public ActionBar getSupportActionBar() {
    throw new AssertionError();
  }
}
