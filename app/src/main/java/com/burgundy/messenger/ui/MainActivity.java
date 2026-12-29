package com.burgundy.messenger.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.burgundy.messenger.R;
import com.burgundy.messenger.core.TdLibManager;
import com.burgundy.messenger.model.ChatItem;
import com.burgundy.messenger.model.MessageItem;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends AppCompatActivity implements TdLibManager.Listener {
    private static final int BG = Color.rgb(19, 9, 14);
    private static final int SURFACE = Color.rgb(33, 17, 25);
    private static final int SURFACE_2 = Color.rgb(43, 23, 34);
    private static final int ACCENT = Color.rgb(157, 49, 87);
    private static final int TEXT = Color.rgb(247, 237, 241);
    private static final int MUTED = Color.rgb(184, 159, 170);

    private TdLibManager td;
    private FrameLayout root;
    private String profileName = "";
    private String profileUsername = "";
    private List<ChatItem> allChats = new ArrayList<>();
    private List<MessageItem> currentMessages = new ArrayList<>();
    private ChatItem currentChat;
    private RecyclerView chatList;
    private ChatAdapter chatAdapter;
    private RecyclerView messageList;
    private MessageAdapter messageAdapter;
    private EditText messageInput;
    private EditText loginInput;
    private TdLibManager.AuthStep authStep = TdLibManager.AuthStep.CONNECTING;
    private String currentScreen = "loading";

    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);
        td = TdLibManager.get(this);
        td.setListener(this);
        root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        setContentView(root);
        showLoading();
        td.start();
    }

    @Override protected void onResume() {
        super.onResume();
        td.setListener(this);
    }

    @Override public void onBackPressed() {
        if (currentChat != null) {
            long chatId = currentChat.id;
            currentChat = null;
            td.closeChat(chatId);
            showHome();
            return;
        }
        if ("search".equals(currentScreen) || "profile".equals(currentScreen)) {
            showHome();
            return;
        }
        super.onBackPressed();
    }

    @Override public void onAuthStep(TdLibManager.AuthStep step, String detail) {
        authStep = step;
        if (step == TdLibManager.AuthStep.READY) showHome();
        else if (step == TdLibManager.AuthStep.CONNECTING) showLoading();
        else showAuth(step, detail);
    }

    @Override public void onAuthError(String message) {
        if (message != null && !message.trim().isEmpty()) Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    @Override public void onChats(List<ChatItem> chats) {
        allChats = new ArrayList<>(chats);
        if (chatAdapter != null) chatAdapter.setItems(allChats);
    }

    @Override public void onMessages(long chatId, List<MessageItem> messages) {
        if (currentChat != null && currentChat.id == chatId && messageAdapter != null) {
            currentMessages = new ArrayList<>(messages);
            messageAdapter.setItems(currentMessages);
            messageList.scrollToPosition(Math.max(0, messageAdapter.getItemCount() - 1));
        }
    }

    @Override public void onProfile(String name, String username) {
        profileName = name == null ? "" : name;
        profileUsername = username == null ? "" : username;
    }

    private void showLoading() {
        currentScreen = "loading";
        LinearLayout panel = new LinearLayout(this);
        panel.setGravity(Gravity.CENTER);
        panel.setOrientation(LinearLayout.VERTICAL);
        TextView logo = label("BURGUNDY", 25, TEXT, true);
        logo.setLetterSpacing(.18f);
        panel.addView(logo);
        TextView progress = label("Подключение…", 13, MUTED, false);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.topMargin = dp(18);
        panel.addView(progress, p);
        setContent(panel);
    }

    private void showAuth(TdLibManager.AuthStep step, String detail) {
        currentScreen = "auth";
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setPadding(dp(28), dp(48), dp(28), dp(34));
        page.setBackgroundColor(BG);

        View mark = new View(this);
        GradientDrawable circle = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFFB34B70, 0xFF5B1832});
        circle.setShape(GradientDrawable.OVAL);
        mark.setBackground(circle);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(dp(78), dp(78));
        mp.bottomMargin = dp(22);
        page.addView(mark, mp);

        TextView title = label("BURGUNDY", 23, TEXT, true);
        title.setLetterSpacing(.14f);
        page.addView(title);

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(22), dp(20), dp(20));
        form.setBackground(round(SURFACE, 24));
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, -2);
        fp.topMargin = dp(42);
        page.addView(form, fp);

        // Значения по умолчанию нужны компилятору: ветка OTHER_DEVICE
        // не использует поле ввода и кнопку, но switch не гарантирует их присваивание.
        String hint = "";
        String action = "";
        int inputType = android.text.InputType.TYPE_CLASS_TEXT;
        switch (step) {
            case PHONE: hint = "Номер телефона"; action = "Продолжить"; inputType = android.text.InputType.TYPE_CLASS_PHONE; break;
            case CODE: hint = "Код подтверждения"; action = "Подтвердить"; inputType = android.text.InputType.TYPE_CLASS_NUMBER; break;
            case PASSWORD: hint = "Пароль Telegram"; action = "Войти"; inputType = android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD; break;
            case EMAIL: hint = "Электронная почта"; action = "Продолжить"; inputType = android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS; break;
            case EMAIL_CODE: hint = "Код из письма"; action = "Подтвердить"; inputType = android.text.InputType.TYPE_CLASS_TEXT; break;
            case REGISTER: hint = "Имя"; action = "Продолжить"; break;
            case OTHER_DEVICE:
                TextView wait = label("Подтверди вход на другом устройстве", 14, MUTED, false);
                form.addView(wait);
                break;
            default: hint = ""; action = "";
        }

        if (step == TdLibManager.AuthStep.REGISTER) {
            EditText first = field("Имя", android.text.InputType.TYPE_CLASS_TEXT);
            EditText last = field("Фамилия", android.text.InputType.TYPE_CLASS_TEXT);
            form.addView(first, fieldParams());
            form.addView(last, fieldParams());
            MaterialButton button = actionButton(action);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, dp(52));
            bp.topMargin = dp(18);
            form.addView(button, bp);
            button.setOnClickListener(v -> { td.submitRegistration(first.getText().toString(), last.getText().toString()); showLoading(); });
        } else if (step != TdLibManager.AuthStep.OTHER_DEVICE) {
            loginInput = field(hint, inputType);
            form.addView(loginInput, fieldParams());
            if ((step == TdLibManager.AuthStep.PASSWORD) && detail != null && !detail.isEmpty()) {
                TextView hintView = label(detail, 12, MUTED, false);
                LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
                hp.topMargin = dp(8);
                form.addView(hintView, hp);
            }
            MaterialButton button = actionButton(action);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, dp(52));
            bp.topMargin = dp(18);
            form.addView(button, bp);
            button.setOnClickListener(v -> submitAuth(step));
            loginInput.setOnEditorActionListener((v, id, event) -> { submitAuth(step); return true; });
            if (step == TdLibManager.AuthStep.CODE) {
                TextView resend = label("Отправить код повторно", 13, MUTED, false);
                resend.setGravity(Gravity.CENTER);
                resend.setPadding(0, dp(16), 0, dp(2));
                resend.setOnClickListener(v -> td.resendCode());
                form.addView(resend);
            }
        }
        setContent(page);
    }

    private void submitAuth(TdLibManager.AuthStep step) {
        String value = loginInput == null ? "" : loginInput.getText().toString().trim();
        if (value.isEmpty()) { loginInput.setError("Введите значение"); return; }
        switch (step) {
            case PHONE: td.submitPhone(value); break;
            case CODE: td.submitCode(value); break;
            case PASSWORD: td.submitPassword(value); break;
            case EMAIL: td.submitEmail(value); break;
            case EMAIL_CODE: td.submitEmailCode(value); break;
            default: return;
        }
        showLoading();
    }

    private void showHome() {
        currentScreen = "home";
        currentChat = null;
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(BG);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(22), dp(18), dp(18), dp(12));
        TextView title = label("BURGUNDY", 20, TEXT, true);
        title.setLetterSpacing(.12f);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView search = label("⌕", 27, TEXT, false);
        search.setGravity(Gravity.CENTER);
        header.addView(search, new LinearLayout.LayoutParams(dp(42), dp(42)));
        search.setOnClickListener(v -> showSearch());
        page.addView(header);

        View line = new View(this); line.setBackgroundColor(0xFF34212A);
        page.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));

        chatList = new RecyclerView(this);
        chatList.setLayoutManager(new LinearLayoutManager(this));
        chatList.setClipToPadding(false);
        chatList.setPadding(0, dp(8), 0, dp(90));
        chatAdapter = new ChatAdapter(allChats, item -> openConversation(item));
        chatList.setAdapter(chatAdapter);
        page.addView(chatList, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setGravity(Gravity.CENTER);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setBackgroundColor(SURFACE);
        bottom.setPadding(dp(8), dp(8), dp(8), dp(8));
        bottom.addView(navButton("Чаты", true, this::showHome), new LinearLayout.LayoutParams(0, dp(52), 1));
        bottom.addView(navButton("Поиск", false, this::showSearch), new LinearLayout.LayoutParams(0, dp(52), 1));
        bottom.addView(navButton("Профиль", false, this::showProfile), new LinearLayout.LayoutParams(0, dp(52), 1));
        page.addView(bottom);

        FrameLayout holder = new FrameLayout(this);
        holder.addView(page);
        MaterialButton fab = new MaterialButton(this);
        fab.setText("+"); fab.setTextSize(25); fab.setTextColor(Color.WHITE);
        fab.setInsetTop(0); fab.setInsetBottom(0); fab.setMinWidth(0); fab.setMinimumWidth(0);
        fab.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        fab.setCornerRadius(dp(30));
        FrameLayout.LayoutParams f = new FrameLayout.LayoutParams(dp(58), dp(58), Gravity.END | Gravity.BOTTOM);
        f.setMargins(0, 0, dp(22), dp(78));
        holder.addView(fab, f);
        fab.setOnClickListener(v -> showSearch());
        setContent(holder);
        animateIn(page);
    }

    private void showSearch() {
        currentScreen = "search";
        LinearLayout page = basePage();
        addHeader(page, "Новый диалог", this::showHome);
        TextView caption = label("Поиск по @username", 13, MUTED, false);
        caption.setPadding(dp(22), dp(20), dp(22), dp(8));
        page.addView(caption);
        EditText input = field("@username", android.text.InputType.TYPE_CLASS_TEXT);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, dp(56));
        ip.setMargins(dp(20), 0, dp(20), 0);
        page.addView(input, ip);
        MaterialButton go = actionButton("Найти");
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-1, dp(52));
        gp.setMargins(dp(20), dp(14), dp(20), 0);
        page.addView(go, gp);
        go.setOnClickListener(v -> { td.searchPublicChat(input.getText().toString()); showHome(); });
        setContent(page);
    }

    private void showProfile() {
        currentScreen = "profile";
        LinearLayout page = basePage();
        addHeader(page, "Профиль", this::showHome);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(22), dp(20), dp(22));
        card.setBackground(round(SURFACE, 22));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.setMargins(dp(18), dp(24), dp(18), 0);
        page.addView(card, cp);
        TextView avatar = label(initials(profileName), 28, TEXT, true);
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(round(ACCENT, 48));
        card.addView(avatar, new LinearLayout.LayoutParams(dp(64), dp(64)));
        TextView name = label(profileName.isEmpty() ? "Telegram" : profileName, 18, TEXT, true);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2); np.topMargin = dp(18);
        card.addView(name, np);
        TextView username = label(profileUsername.isEmpty() ? "" : "@" + profileUsername, 13, MUTED, false);
        card.addView(username);
        MaterialButton logout = actionButton("Выйти");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(52)); lp.setMargins(dp(18), dp(24), dp(18), 0);
        page.addView(logout, lp);
        logout.setOnClickListener(v -> new AlertDialog.Builder(this).setMessage("Выйти из аккаунта Telegram?")
                .setNegativeButton("Отмена", null).setPositiveButton("Выйти", (d,w) -> { td.logout(); showLoading(); }).show());
        setContent(page);
    }

    private void openConversation(ChatItem item) {
        currentScreen = "chat";
        currentChat = item;
        currentMessages = new ArrayList<>();
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(BG);
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(10), dp(10), dp(16), dp(10));
        TextView back = label("‹", 32, TEXT, false);
        back.setGravity(Gravity.CENTER);
        header.addView(back, new LinearLayout.LayoutParams(dp(42), dp(46)));
        back.setOnClickListener(v -> { td.closeChat(item.id); showHome(); });
        LinearLayout titleBox = new LinearLayout(this); titleBox.setOrientation(LinearLayout.VERTICAL);
        titleBox.addView(label(item.title, 17, TEXT, true));
        header.addView(titleBox, new LinearLayout.LayoutParams(0, -2, 1));
        page.addView(header);

        messageList = new RecyclerView(this);
        LinearLayoutManager manager = new LinearLayoutManager(this);
        manager.setStackFromEnd(true);
        messageList.setLayoutManager(manager);
        messageAdapter = new MessageAdapter(currentMessages);
        messageList.setAdapter(messageAdapter);
        messageList.setClipToPadding(false);
        messageList.setPadding(dp(8), dp(8), dp(8), dp(8));
        page.addView(messageList, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout composer = new LinearLayout(this);
        composer.setGravity(Gravity.CENTER_VERTICAL);
        composer.setPadding(dp(10), dp(8), dp(10), dp(10));
        composer.setBackgroundColor(SURFACE);
        messageInput = field("Сообщение", android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        messageInput.setMinLines(1); messageInput.setMaxLines(4);
        composer.addView(messageInput, new LinearLayout.LayoutParams(0, dp(48), 1));
        MaterialButton send = actionButton("➤");
        send.setTextSize(20); send.setCornerRadius(dp(24));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(dp(48), dp(48)); sp.leftMargin = dp(8);
        composer.addView(send, sp);
        send.setOnClickListener(v -> sendCurrentMessage());
        messageInput.setOnEditorActionListener((v, actionId, event) -> { sendCurrentMessage(); return true; });
        page.addView(composer);

        setContent(page);
        animateIn(page);
        td.openChat(item.id);
    }

    private void sendCurrentMessage() {
        if (currentChat == null || messageInput == null) return;
        String text = messageInput.getText().toString().trim();
        if (text.isEmpty()) return;
        messageInput.setText("");
        td.sendText(currentChat.id, text);
    }

    private LinearLayout basePage() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(BG);
        return page;
    }
    private void addHeader(LinearLayout page, String title, Runnable back) {
        LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(dp(12), dp(10), dp(18), dp(10));
        TextView arrow = label("‹", 32, TEXT, false); arrow.setGravity(Gravity.CENTER);
        row.addView(arrow, new LinearLayout.LayoutParams(dp(42), dp(46))); arrow.setOnClickListener(v -> back.run());
        row.addView(label(title, 18, TEXT, true)); page.addView(row);
    }
    private View navButton(String title, boolean selected, Runnable action) {
        TextView view = label(title, 13, selected ? 0xFFE8B5C5 : MUTED, selected);
        view.setGravity(Gravity.CENTER);
        view.setOnClickListener(v -> action.run());
        return view;
    }
    private void setContent(View view) {
        root.removeAllViews();
        root.addView(view, new FrameLayout.LayoutParams(-1, -1));
        animateIn(view);
    }
    private void animateIn(View view) {
        AlphaAnimation anim = new AlphaAnimation(0f, 1f);
        anim.setDuration(220); anim.setFillAfter(true); view.startAnimation(anim);
    }
    private TextView label(String text, float size, int color, boolean bold) {
        TextView view = new TextView(this); view.setText(text); view.setTextSize(size); view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }
    private EditText field(String hint, int type) {
        EditText edit = new EditText(this); edit.setSingleLine(type != (android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE));
        edit.setTextColor(TEXT); edit.setHintTextColor(MUTED); edit.setHint(hint); edit.setTextSize(15); edit.setInputType(type);
        edit.setPadding(dp(16), dp(8), dp(16), dp(8)); edit.setBackground(round(SURFACE_2, 14));
        return edit;
    }
    private LinearLayout.LayoutParams fieldParams() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(54)); p.bottomMargin = dp(10); return p;
    }
    private MaterialButton actionButton(String text) {
        MaterialButton b = new MaterialButton(this);
        b.setText(text); b.setTextColor(Color.WHITE); b.setTextSize(14); b.setCornerRadius(dp(15));
        b.setInsetTop(0); b.setInsetBottom(0); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        return b;
    }
    private GradientDrawable round(int color, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private String initials(String value) {
        if (value == null || value.trim().isEmpty()) return "B";
        String[] parts = value.trim().split("\\s+");
        return (parts[0].substring(0,1) + (parts.length > 1 ? parts[1].substring(0,1) : "")).toUpperCase(Locale.getDefault());
    }

    private final class ChatAdapter extends RecyclerView.Adapter<ChatHolder> {
        private List<ChatItem> items; private final ChatClick click;
        ChatAdapter(List<ChatItem> items, ChatClick click) { this.items = new ArrayList<>(items); this.click = click; }
        void setItems(List<ChatItem> list) { items = new ArrayList<>(list); notifyDataSetChanged(); }
        @Override public ChatHolder onCreateViewHolder(android.view.ViewGroup parent, int viewType) {
            LinearLayout row = new LinearLayout(MainActivity.this); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(dp(18), dp(12), dp(18), dp(12));
            TextView avatar = label("B", 16, TEXT, true); avatar.setGravity(Gravity.CENTER); avatar.setBackground(round(ACCENT, 30));
            row.addView(avatar, new LinearLayout.LayoutParams(dp(50), dp(50)));
            LinearLayout texts = new LinearLayout(MainActivity.this); texts.setOrientation(LinearLayout.VERTICAL); texts.setPadding(dp(14), 0, 0, 0);
            row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
            TextView title = label("", 15, TEXT, true); texts.addView(title);
            TextView preview = label("", 12, MUTED, false); LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2); pp.topMargin = dp(5); texts.addView(preview, pp);
            LinearLayout right = new LinearLayout(MainActivity.this); right.setOrientation(LinearLayout.VERTICAL); right.setGravity(Gravity.END);
            TextView time = label("", 10, MUTED, false); right.addView(time);
            TextView unread = label("", 10, Color.WHITE, true); unread.setGravity(Gravity.CENTER); unread.setBackground(round(ACCENT, 20));
            LinearLayout.LayoutParams up = new LinearLayout.LayoutParams(-2, dp(20)); up.topMargin = dp(8); right.addView(unread, up);
            row.addView(right);
            View divider = new View(MainActivity.this); divider.setBackgroundColor(0xFF2D1C25);
            LinearLayout container = new LinearLayout(MainActivity.this); container.setOrientation(LinearLayout.VERTICAL); container.addView(row); container.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
            return new ChatHolder(container, title, preview, time, unread, avatar);
        }
        @Override public void onBindViewHolder(ChatHolder h, int position) {
            ChatItem item = items.get(position); h.title.setText(item.title); h.preview.setText(item.preview); h.time.setText(item.time); h.avatar.setText(initials(item.title));
            h.unread.setText(item.unread > 0 ? String.valueOf(item.unread) : ""); h.unread.setVisibility(item.unread > 0 ? View.VISIBLE : View.GONE);
            h.itemView.setOnClickListener(v -> click.open(item));
        }
        @Override public int getItemCount() { return items.size(); }
    }
    private static final class ChatHolder extends RecyclerView.ViewHolder {
        final TextView title, preview, time, unread, avatar;
        ChatHolder(View v, TextView t, TextView p, TextView tm, TextView u, TextView a) { super(v); title=t; preview=p; time=tm; unread=u; avatar=a; }
    }
    private interface ChatClick { void open(ChatItem item); }

    private final class MessageAdapter extends RecyclerView.Adapter<MessageHolder> {
        private List<MessageItem> items;
        MessageAdapter(List<MessageItem> items) { this.items = new ArrayList<>(items); }
        void setItems(List<MessageItem> list) { items = new ArrayList<>(list); notifyDataSetChanged(); }
        @Override public MessageHolder onCreateViewHolder(android.view.ViewGroup parent, int type) {
            LinearLayout outer = new LinearLayout(MainActivity.this); outer.setOrientation(LinearLayout.VERTICAL); outer.setPadding(dp(6), dp(4), dp(6), dp(4));
            MaterialCardView bubble = new MaterialCardView(MainActivity.this); bubble.setCardElevation(0); bubble.setRadius(dp(17));
            LinearLayout content = new LinearLayout(MainActivity.this); content.setOrientation(LinearLayout.VERTICAL); content.setPadding(dp(13), dp(9), dp(13), dp(7));
            TextView body = label("", 14, TEXT, false); content.addView(body);
            TextView time = label("", 10, 0xFFCBB3BE, false); time.setGravity(Gravity.RIGHT);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2); tp.topMargin = dp(3); content.addView(time, tp);
            bubble.addView(content); outer.addView(bubble, new LinearLayout.LayoutParams(-2, -2));
            return new MessageHolder(outer, bubble, body, time);
        }
        @Override public void onBindViewHolder(MessageHolder h, int position) {
            MessageItem item = items.get(position); h.body.setText(item.text); h.time.setText(item.time);
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) h.bubble.getLayoutParams();
            params.gravity = item.outgoing ? Gravity.RIGHT : Gravity.LEFT;
            params.width = Math.min(dp(300), (int)(getResources().getDisplayMetrics().widthPixels * .78f));
            h.bubble.setLayoutParams(params);
            h.bubble.setCardBackgroundColor(item.outgoing ? 0xFF673145 : SURFACE_2);
            h.itemView.setOnClickListener(null);
        }
        @Override public int getItemCount() { return items.size(); }
    }
    private static final class MessageHolder extends RecyclerView.ViewHolder {
        final MaterialCardView bubble; final TextView body, time;
        MessageHolder(View v, MaterialCardView b, TextView body, TextView time) { super(v); bubble=b; this.body=body; this.time=time; }
    }
}
