package com.example.nativeplugin;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.UIN.Tool.plugin.PluginContext;
import com.UIN.Tool.plugin.PluginInterface;
import com.UIN.Tool.plugin.UinTheme;
import com.UIN.Tool.plugin.UinViews;

import org.json.JSONObject;

/**
 * 原生插件完整测试 - 原生插件基线（UIN 组件版）
 *
 * 这份模板的目标不是「能跑」，而是「照着改就有宿主的样子」：
 *  - 所有颜色 / 圆角 / 字号 / 间距都来自 UinTheme，深色与换肤自动跟随；
 *  - 按钮 / 输入框 / 复选 / 开关 / 滑杆 / 下拉 / 标签 / 分段 / 列表 / 进度
 *    全部先定义好，并且点击都有可见反馈；
 *  - 直接打开与「从文件管理器打开」两种入口都处理；
 *  - 完成时用 PluginContext.finish() 发回执，宿主会刷新并定位。
 *
 * 用法：把本文件里演示用的「输出」区域换成你自己的业务逻辑即可。
 * 注意：不要在业务代码里硬编码色值，统一走 UinTheme。
 */
public class MainPlugin implements PluginInterface {

    private static final String TAG = "原生插件完整测试";

    private PluginContext pluginContext;
    private Context context;

    private LinearLayout content;
    private TextView openDataBanner;
    private TextView openModeChip;
    private TextView openPathText;
    private TextView outputText;
    private EditText messageInput;
    private TextView sliderValue;
    private ProgressBar sliderProgress;

    /** 从文件管理器投递进来的文件路径（直接打开时为空） */
    private String openFilePath = null;

    // ==================== 主题色板 ====================

    /**
     * 7.1.0 起宿主提供 UinTheme，原生插件不再自己抄色值。
     * 这里集中取一次，业务代码只认字段名。
     */
    private static final class Palette {
        final int textPrimary;
        final int textSecondary;
        final int textHint;
        final int background;
        final int surface;
        final int surfaceVariant;
        final int divider;
        final int primary;
        final int onPrimary;
        final int success;
        final int warning;
        final int error;
        final int info;

        private Palette(Context context) {
            textPrimary = UinTheme.getColorTextPrimary(context);
            textSecondary = UinTheme.getColorTextSecondary(context);
            textHint = UinTheme.getColorTextHint(context);
            background = UinTheme.getColorBackground(context);
            surface = UinTheme.getColorSurface(context);
            surfaceVariant = UinTheme.getColorSurfaceVariant(context);
            divider = UinTheme.getColorDivider(context);
            primary = UinTheme.getColorPrimary(context);
            onPrimary = UinTheme.getOnPrimary(context);
            success = UinTheme.getColorSuccess(context);
            warning = UinTheme.getColorWarning(context);
            error = UinTheme.getColorError(context);
            info = UinTheme.getColorInfo(context);
        }

        static Palette of(Context context) {
            return new Palette(context);
        }
    }

    private Palette palette;

    // ==================== 生命周期 ====================

    @Override
    public View onCreateView(Context context, ViewGroup container, Bundle savedInstanceState) {
        this.context = context;
        this.pluginContext = (context instanceof PluginContext) ? (PluginContext) context : null;
        this.palette = Palette.of(context);

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(palette.background);

        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(space(16), space(16), space(16), space(32));
        scroll.addView(content, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        buildHeader();
        buildOpenDataBanner();
        buildOpenModeCard();
        buildButtonsCard();
        buildInputCard();
        buildSelectionCard();
        buildSliderCard();
        buildDropdownCard();
        buildChipsCard();
        buildListCard();
        buildFinishCard();
        buildOutputCard();

        applyOpenData(null);
        return scroll;
    }

    @Override
    public void onHostEvent(String event, Bundle data) {
        if (!"host.open".equals(event) || data == null) return;
        applyOpenData(data.getString("openDataJson"));
    }

    @Override
    public void onResume() { }

    @Override
    public void onPause() { }

    @Override
    public void onDestroy() {
        content = null;
        pluginContext = null;
        context = null;
    }

    @Override
    public boolean onBackPressed() {
        return false;
    }

    @Override
    public Bundle onSaveInstanceState() {
        return null;
    }

    @Override
    public String getPluginTitle() {
        return "原生插件完整测试";
    }

    // ==================== 界面 ====================

    private void buildHeader() {
        TextView title = text("原生插件完整测试", palette.textPrimary, UinTheme.getTextTitleSize(context));
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        content.addView(title);

        TextView desc = text("演示原生插件的完整界面：宿主主题、常用控件、两种打开方式与完成回执", palette.textSecondary, UinTheme.getTextCaptionSize(context));
        LinearLayout.LayoutParams descParams = matchWrap();
        descParams.topMargin = space(4);
        descParams.bottomMargin = space(16);
        content.addView(desc, descParams);
    }

    private void buildOpenDataBanner() {
        openDataBanner = text("正在检查打开方式…", palette.textSecondary, UinTheme.getTextCaptionSize(context));
        openDataBanner.setPadding(space(12), space(10), space(12), space(10));
        openDataBanner.setBackground(shapeWithStroke(
                alpha(palette.info, 0.10f), palette.info, UinTheme.getRadiusInput(context), 1));
        LinearLayout.LayoutParams params = matchWrap();
        params.bottomMargin = space(12);
        content.addView(openDataBanner, params);
    }

    private void buildOpenModeCard() {
        LinearLayout card = card("打开方式", "直接打开时没有文件，界面也必须是一个完整可用的工具。");

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView label = text("当前模式", palette.textSecondary, UinTheme.getTextBodySize(context));
        row.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        openModeChip = chip("检测中", palette.info);
        row.addView(openModeChip);
        card.addView(row);

        openPathText = text("尚未收到文件", palette.textHint, UinTheme.getTextCaptionSize(context));
        LinearLayout.LayoutParams pathParams = matchWrap();
        pathParams.topMargin = space(8);
        card.addView(openPathText, pathParams);
    }

    private void buildButtonsCard() {
        LinearLayout card = card("按钮", "四种角色：主要 / 描边 / 文字 / 危险。点击都有反馈。");

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);

        Button primary = button("主要操作", ButtonRole.PRIMARY);
        primary.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                toast("主要按钮已点击");
                appendOutput("主要按钮已点击");
            }
        });
        row.addView(primary, weight());

        Button secondary = button("描边", ButtonRole.OUTLINE);
        secondary.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                appendOutput("描边按钮已点击");
            }
        });
        row.addView(secondary, weight());
        card.addView(row);

        LinearLayout row2 = new LinearLayout(context);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams row2Params = matchWrap();
        row2Params.topMargin = space(8);
        card.addView(row2, row2Params);

        Button textButton = button("文字按钮", ButtonRole.TEXT);
        textButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                appendOutput("文字按钮已点击");
            }
        });
        row2.addView(textButton, weight());

        Button danger = button("危险操作", ButtonRole.DESTRUCTIVE);
        danger.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                appendOutput("危险按钮已点击（示例，不执行删除）");
            }
        });
        row2.addView(danger, weight());
    }

    private void buildInputCard() {
        LinearLayout card = card("输入", "单行 / 多行 / 密码；聚焦时描边变主题色。");

        EditText single = input("单行文本", false);
        single.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable s) {
                if (s.length() > 0) appendOutput("输入：" + s);
            }
        });
        card.addView(single);

        EditText password = input("密码（示例）", true);
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout.LayoutParams passwordParams = matchWrap();
        passwordParams.topMargin = space(8);
        card.addView(password, passwordParams);

        EditText multiline = input("多行文本…", false);
        multiline.setSingleLine(false);
        multiline.setMinLines(3);
        multiline.setGravity(Gravity.TOP | Gravity.START);
        multiline.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        LinearLayout.LayoutParams multiParams = matchWrap();
        multiParams.topMargin = space(8);
        card.addView(multiline, multiParams);
    }

    private void buildSelectionCard() {
        LinearLayout card = card("选择与开关", "复选、开关都会即时更新右侧状态。");

        LinearLayout checkRow = new LinearLayout(context);
        checkRow.setOrientation(LinearLayout.HORIZONTAL);
        checkRow.setGravity(Gravity.CENTER_VERTICAL);

        CheckBox check = UinViews.checkbox(context, "启用复选");
        check.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean checked) {
                appendOutput("复选：" + checked);
            }
        });
        checkRow.addView(check, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch toggle = UinViews.toggle(context, "开关");
        toggle.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean checked) {
                appendOutput("开关：" + checked);
            }
        });
        checkRow.addView(toggle);
        card.addView(checkRow);

        // 分段控件：外层胶囊、选中态切换全部由宿主生成，插件只给选项与回调。
        final String[] options = {"日", "周", "月"};
        LinearLayout segment = UinViews.segmented(
                context, options, 0, new UinViews.OnSegmentSelected() {
                    @Override public void onSelected(int index) {
                        appendOutput("分段选择：" + options[index]);
                    }
                });
        LinearLayout.LayoutParams segmentParams = matchWrap();
        segmentParams.topMargin = space(10);
        card.addView(segment, segmentParams);
    }

    private void buildSliderCard() {
        LinearLayout card = card("滑杆与进度", "拖动滑杆，上面的进度条与数值同步。");

        LinearLayout labelRow = new LinearLayout(context);
        labelRow.setOrientation(LinearLayout.HORIZONTAL);
        labelRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView label = text("数值", palette.textSecondary, UinTheme.getTextBodySize(context));
        labelRow.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        sliderValue = chip("40%", palette.primary);
        labelRow.addView(sliderValue);
        card.addView(labelRow);

        sliderProgress = UinViews.progress(context, 100, 40);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(dp(6), UinTheme.getProgressHeight(context)));
        progressParams.topMargin = space(8);
        card.addView(sliderProgress, progressParams);

        SeekBar seek = UinViews.slider(context, 100, 40);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                sliderProgress.setProgress(value);
                sliderValue.setText(value + "%");
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                appendOutput("滑杆：" + bar.getProgress());
            }
        });
        LinearLayout.LayoutParams seekParams = matchWrap();
        seekParams.topMargin = space(4);
        card.addView(seek, seekParams);
    }

    private void buildDropdownCard() {
        LinearLayout card = card("下拉选择", "宿主自绘菜单：surface 底、圆角、选中项主题色，不再是系统灰底。");

        LinearLayout dropdown = UinViews.dropdown(
                context, new String[]{"选项 A", "选项 B", "选项 C"}, 0,
                new UinViews.OnItemSelected() {
                    @Override public void onSelected(int index) {
                        appendOutput("下拉选择：" + index);
                    }
                });
        card.addView(dropdown, matchWrap());
    }

    private void buildChipsCard() {
        LinearLayout card = card("标签与状态", "标签可点击切换选中态；状态色与宿主语义一致。");

        LinearLayout chips = new LinearLayout(context);
        chips.setOrientation(LinearLayout.HORIZONTAL);

        final String[] labels = {"全部", "文本", "图片", "压缩包"};
        for (int i = 0; i < labels.length; i++) {
            final String label = labels[i];
            final TextView chip = chip(label, i == 0 ? palette.onPrimary : palette.textSecondary);
            chip.setBackground(shape(i == 0 ? palette.primary : palette.surfaceVariant, 999));
            chip.setPadding(space(12), space(5), space(12), space(5));
            // 初始选中态写进 tag：否则第一下点击被当成「取消选中」，看起来像没反应。
            chip.setTag(i == 0 ? Boolean.TRUE : Boolean.FALSE);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    boolean active = v.getTag() == Boolean.TRUE;
                    v.setTag(active ? Boolean.FALSE : Boolean.TRUE);
                    TextView tv = (TextView) v;
                    tv.setTextColor(active ? palette.textSecondary : palette.onPrimary);
                    v.setBackground(shape(active ? palette.surfaceVariant : palette.primary, 999));
                    appendOutput("标签：" + label + (active ? " 取消" : " 选中"));
                }
            });
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chipParams.rightMargin = space(8);
            chips.addView(chip, chipParams);
        }
        card.addView(chips, matchWrap());

        LinearLayout status = new LinearLayout(context);
        status.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams statusParams = matchWrap();
        statusParams.topMargin = space(10);
        card.addView(status, statusParams);

        String[] names = {"成功", "警告", "错误", "信息"};
        int[] colors = {palette.success, palette.warning, palette.error, palette.info};
        for (int i = 0; i < names.length; i++) {
            TextView badge = chip(names[i], colors[i]);
            LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            badgeParams.rightMargin = space(8);
            status.addView(badge, badgeParams);
        }
    }

    private void buildListCard() {
        LinearLayout card = card("列表", "列表项整行可点，右侧状态与操作按钮各自独立。");

        card.addView(listItem("A", "列表项标题", "副标题说明文字", "完成", new View.OnClickListener() {
            @Override public void onClick(View v) {
                appendOutput("点击了列表项 A");
            }
        }));

        View divider = UinViews.divider(context);
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
        dividerParams.topMargin = space(4);
        dividerParams.bottomMargin = space(4);
        card.addView(divider, dividerParams);

        card.addView(listItem("B", "第二项", "右侧可放操作按钮", "查看", new View.OnClickListener() {
            @Override public void onClick(View v) {
                appendOutput("点击了列表项 B");
            }
        }));
    }

    private void buildFinishCard() {
        LinearLayout card = card("处理完成", "finish() 后宿主会刷新文件列表；focus 只用于定位，不会自动打开文件。");

        messageInput = input("提示文字（可选，最多 200 字）", false);
        card.addView(messageInput);

        Button finish = button("完成并返回", ButtonRole.PRIMARY);
        finish.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sendFinish(true);
            }
        });
        LinearLayout.LayoutParams finishParams = matchWrap();
        finishParams.topMargin = space(10);
        card.addView(finish, finishParams);

        Button finishOnly = button("只发送回执", ButtonRole.TEXT);
        finishOnly.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sendFinish(false);
            }
        });
        LinearLayout.LayoutParams onlyParams = matchWrap();
        onlyParams.topMargin = space(6);
        card.addView(finishOnly, onlyParams);
    }

    private void buildOutputCard() {
        LinearLayout card = card("输出", "所有交互都会记录在这里，方便确认控件已经生效。");
        outputText = text("等待操作…", palette.textSecondary, UinTheme.getTextCaptionSize(context));
        outputText.setTextIsSelectable(true);
        card.addView(outputText);
    }

    // ==================== 打开数据 ====================

    /** 解析投递 JSON：有 filePath 就是文件模式，否则是直接打开。 */
    private void applyOpenData(String json) {
        String path = "";
        String name = "";
        String kind = "";
        if (json != null && !json.isEmpty()) {
            try {
                JSONObject obj = new JSONObject(json);
                path = obj.optString("filePath", "");
                name = obj.optString("name", "");
                kind = obj.optString("kind", "");
                if (path.isEmpty() && obj.optJSONArray("files") != null
                        && obj.optJSONArray("files").length() > 0) {
                    JSONObject first = obj.optJSONArray("files").optJSONObject(0);
                    if (first != null) {
                        path = first.optString("filePath", "");
                        if (name.isEmpty()) name = first.optString("name", "");
                    }
                }
            } catch (Exception ignored) {
            }
        }

        openFilePath = path.isEmpty() ? null : path;
        if (openDataBanner != null) {
            if (openFilePath != null) {
                openDataBanner.setText("已接收到文件：" + (name.isEmpty() ? openFilePath : name));
                openDataBanner.setTextColor(palette.success);
                openDataBanner.setBackground(shapeWithStroke(
                        alpha(palette.success, 0.10f), palette.success, UinTheme.getRadiusInput(context), 1));
            } else if ("text".equals(kind) || "url".equals(kind)) {
                openDataBanner.setText("已接收到外部内容（文本 / 链接）");
                openDataBanner.setTextColor(palette.info);
                openDataBanner.setBackground(shapeWithStroke(
                        alpha(palette.info, 0.10f), palette.info, UinTheme.getRadiusInput(context), 1));
            } else {
                openDataBanner.setText("直接打开：没有收到文件，界面照常可用");
                openDataBanner.setTextColor(palette.warning);
                openDataBanner.setBackground(shapeWithStroke(
                        alpha(palette.warning, 0.12f), palette.warning, UinTheme.getRadiusInput(context), 1));
            }
        }

        if (openPathText != null) {
            openPathText.setText(openFilePath == null ? "尚未收到文件" : openFilePath);
            openPathText.setTextColor(openFilePath == null ? palette.textHint : palette.textSecondary);
        }

        if (openModeChip != null) {
            if (openFilePath != null) {
                openModeChip.setText("文件模式");
                openModeChip.setTextColor(palette.success);
                openModeChip.setBackground(shapeWithStroke(
                        alpha(palette.success, 0.14f), palette.success, 999, 1));
            } else {
                openModeChip.setText("直接打开");
                openModeChip.setTextColor(palette.info);
                openModeChip.setBackground(shapeWithStroke(
                        alpha(palette.info, 0.14f), palette.info, 999, 1));
            }
        }

        if (openFilePath != null) {
            appendOutput("收到投递文件：" + openFilePath);
        }
    }

    /**
     * 发回执；close 为 true 时同时关闭插件。
     * 老插件不调这个方法也能正常工作 —— 宿主退出时会自己刷新。
     */
    private void sendFinish(boolean close) {
        if (pluginContext != null) {
            Bundle result = new Bundle();
            result.putBoolean("refresh", true);
            String message = messageInput == null ? "" : messageInput.getText().toString().trim();
            if (!message.isEmpty()) result.putString("message", message);
            if (openFilePath != null) result.putString("focus", openFilePath);
            pluginContext.finish(result);
            appendOutput("已发送回执" + (message.isEmpty() ? "" : "：" + message));
        }
        if (close) {
            // 11.txt 第 2 条：Activity 本身也是 ContextWrapper。原先的循环先解包、
            // 解完才判断，结果一路解到 Activity 下面的 ContextImpl，
            // `base instanceof Activity` 永远为 false —— 「完成并返回」只发回执、不关页。
            // 正确做法：每解一层**先判断是不是 Activity**，命中就 finish。
            Context base = pluginContext;
            while (base != null) {
                if (base instanceof Activity) {
                    ((Activity) base).finish();
                    break;
                }
                if (!(base instanceof ContextWrapper)) break;
                Context next = ((ContextWrapper) base).getBaseContext();
                if (next == null || next == base) break;
                base = next;
            }
        }
    }

    // ==================== 组件 ====================

    /** 卡片：surface 底 + 大圆角 + 细描边，标题左侧带主题色竖条。 */
    private LinearLayout card(String title, String subtitle) {
        LinearLayout card = UinViews.card(context, title, subtitle);
        content.addView(card);
        return card;
    }

    private enum ButtonRole { PRIMARY, OUTLINE, TEXT, DESTRUCTIVE }

    /** 统一按钮：圆角、最小高度、点击涟漪、角色配色。 */
    private Button button(String label, ButtonRole role) {
        return UinViews.button(context, label, role.ordinal());
    }

    /** 输入框：surfaceVariant 底 + 圆角 + 聚焦描边（用 background 状态列表近似）。 */
    private EditText input(String hint, boolean password) {
        return UinViews.input(context, hint, password);
    }

    /** 小标签 / 徽标。 */
    private TextView chip(String label, int color) {
        return UinViews.chip(context, label, color);
    }

    /** 列表项：圆形首字母 + 标题/副标题 + 右侧状态；整行可点。 */
    private View listItem(String avatar, String title, String subtitle, String trailing,
                          View.OnClickListener onClick) {
        return UinViews.listItem(context, avatar, title, subtitle, trailing, onClick);
    }

    // ==================== 小工具 ====================

    private TextView text(String value, int color, float sizePx) {
        return UinViews.text(context, value, color, sizePx);
    }

    private GradientDrawable shape(int fill, int radius) {
        return UinViews.shape(fill, radius);
    }

    private GradientDrawable shapeWithStroke(int fill, int stroke, int radius, int strokeWidth) {
        return UinViews.shapeWithStroke(fill, stroke, radius, strokeWidth);
    }

    /** 统一的点击涟漪：content 外面再包一层 RippleDrawable，避免控件看起来是死的。 */
    private Drawable ripple(int color, Drawable content) {
        return UinViews.ripple(color, content);
    }

    private int alpha(int color, float factor) {
        return UinViews.alpha(color, factor);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.rightMargin = space(8);
        return params;
    }

    private void appendOutput(String line) {
        if (outputText == null) return;
        String old = outputText.getText().toString();
        if ("等待操作…".equals(old)) old = "";
        outputText.setText(old.isEmpty() ? line : (line + "\n" + old));
    }

    private void toast(String message) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
    }

    private int space(int value) {
        return UinTheme.dp(context, value);
    }

    private int dp(int value) {
        return UinTheme.dp(context, value);
    }
}
