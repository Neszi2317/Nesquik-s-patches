package androidx.fragment.app;

public class Fragment {
  public FragmentActivity requireActivity() {
    throw new AssertionError();
  }

  public android.content.Context requireContext() {
    throw new AssertionError();
  }
}
