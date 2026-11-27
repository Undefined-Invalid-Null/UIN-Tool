/* ==========================================================================
 * Web 插件脚本基线
 *
 * 目标：把「插件怎么写」变成「照着改文案」。
 *  - 所有宿主能力都经过一层 safe 包装，桥不存在（浏览器预览）时页面不报错；
 *  - 直接打开 / 从文件管理器打开两种入口都处理；
 *  - finish() 回执示例放在概览页，插件作者复制即可用。
 * ========================================================================== */

// ==================== 基础工具 ====================

function hasBridge() {
    return typeof UINPlugin !== 'undefined' && UINPlugin !== null;
}

function j(v) {
    try { return JSON.parse(v); } catch (e) { return null; }
}

/** 调桥，失败不抛：页面在普通浏览器里打开时也能正常预览。 */
function api(name) {
    var args = Array.prototype.slice.call(arguments, 1);
    if (!hasBridge() || typeof UINPlugin[name] !== 'function') {
        console.warn('[plugin] bridge method missing:', name);
        return null;
    }
    try {
        return UINPlugin[name].apply(UINPlugin, args);
    } catch (e) {
        console.error('[plugin] bridge call failed:', name, e);
        return null;
    }
}

/** 回调式接口：自动登记/清理，超时也会清理，避免回调表无限增长。 */
function apiCallback(method) {
    var args = Array.prototype.slice.call(arguments, 1);
    var done = args.pop();
    var id = 'cb_' + Date.now() + '_' + Math.floor(Math.random() * 10000);
    window.UINPluginCallbacks = window.UINPluginCallbacks || {};
    var timer = setTimeout(function () {
        if (window.UINPluginCallbacks[id]) {
            delete window.UINPluginCallbacks[id];
            done({ success: false, error: 'timeout' });
        }
    }, 20000);
    window.UINPluginCallbacks[id] = function (raw) {
        clearTimeout(timer);
        delete window.UINPluginCallbacks[id];
        done(j(raw) || { raw: raw });
    };
    args.push(id);
    api.apply(null, [method].concat(args));
}

function toast(message) {
    if (hasBridge()) api('callHost', 'toast', String(message));
    console.log('[plugin] toast:', message);
}

function finish(payload) {
    if (hasBridge() && typeof UINPlugin.finish === 'function') {
        UINPlugin.finish(JSON.stringify(payload || {}));
        log('success', 'finish() 已发送: ' + JSON.stringify(payload || {}));
    } else {
        log('warning', '当前环境没有 finish()，跳过回执');
    }
}

/** 关闭插件；宿主会在退出时交付回执。 */
function closePlugin() {
    if (hasBridge()) api('callHost', 'finish', '');
}

// ==================== 日志 ====================

function log(type, message) {
    var list = document.getElementById('logList');
    if (!list) return;
    var entry = document.createElement('div');
    entry.className = 'uin-log-entry';
    var time = document.createElement('span');
    time.className = 'uin-log-time';
    time.textContent = new Date().toLocaleTimeString();
    var text = document.createElement('span');
    text.className = 'uin-log-' + type;
    text.textContent = '[' + type + '] ' + message;
    entry.appendChild(time);
    entry.appendChild(text);
    list.insertBefore(entry, list.firstChild);
    while (list.childElementCount > 100) list.removeChild(list.lastChild);
}

function clearLog() {
    var list = document.getElementById('logList');
    if (list) list.innerHTML = '';
}

function demoLog() {
    log('info', '手动写入的一条日志');
    toast('已写入日志');
}

// ==================== 标签页 ====================

function initTabs() {
    var buttons = document.querySelectorAll('.uin-tab');
    buttons.forEach(function (btn) {
        btn.addEventListener('click', function () {
            buttons.forEach(function (b) { b.classList.remove('active'); });
            btn.classList.add('active');
            document.querySelectorAll('.uin-pane').forEach(function (pane) {
                pane.classList.remove('active');
            });
            var pane = document.getElementById('pane-' + btn.getAttribute('data-tab'));
            if (pane) pane.classList.add('active');
        });
    });
}

// ==================== 概览 ====================

function demoToast() {
    toast('来自插件的短提示');
    log('info', 'toast 已调用');
}

function demoAlert() {
    if (hasBridge()) {
        api('callHost', 'alert', '这是宿主统一风格的提示弹窗。');
    } else {
        alert('这是宿主统一风格的提示弹窗。');
    }
    log('info', 'alert 已调用');
}

function demoConfirm() {
    apiCallback('showConfirmDialog', '确认操作', '这是一个可取消的确认框。', function (res) {
        var ok = res && (res.confirm === true || res.result === true || res.value === true);
        toast(ok ? '你点了确认' : '已取消');
        log('info', 'confirm 结果: ' + JSON.stringify(res));
    });
}

function demoLoading() {
    api('showLoading', '处理中…');
    setTimeout(function () {
        api('hideLoading');
        toast('处理完成');
        log('success', '加载框已关闭');
    }, 1200);
}

function finishOnly() {
    var message = document.getElementById('finishMessage').value.trim();
    var payload = { refresh: true };
    if (message) payload.message = message;
    var file = openFilePath();
    if (file) payload.focus = file;
    finish(payload);
    toast('已发送回执');
}

function finishAndClose() {
    finishOnly();
    setTimeout(closePlugin, 120);
}

// ==================== 控件演示 ====================

function setControlResult(text) {
    var el = document.getElementById('controlResult');
    if (el) el.textContent = text;
}

function onTextChange(value) {
    setControlResult('单行文本: ' + value);
}

function onSelectChange(value) {
    setControlResult('下拉选择: ' + value);
}

function onSwitchChange(checked) {
    setControlResult('开关: ' + (checked ? '开' : '关'));
}

var checkedItems = {};

function onCheckChange(name, checked) {
    checkedItems[name] = checked;
    setControlResult('复选: ' + JSON.stringify(checkedItems));
}

function onRadioChange(value) {
    setControlResult('单选: ' + value);
}

function onRangeChange(value) {
    document.getElementById('rangeValue').textContent = value;
    document.getElementById('rangeBar').style.width = value + '%';
}

function toggleChip(chip) {
    chip.classList.toggle('active');
}

function selectSeg(btn) {
    btn.parentElement.querySelectorAll('button').forEach(function (b) {
        b.classList.remove('active');
    });
    btn.classList.add('active');
    log('info', '分段选择: ' + btn.textContent);
}

var progressTimer = null;

function runProgress() {
    if (progressTimer) clearInterval(progressTimer);
    var bar = document.getElementById('demoProgress');
    var label = document.getElementById('progressLabel');
    var value = 0;
    bar.style.width = '0%';
    label.textContent = '0%';
    progressTimer = setInterval(function () {
        value += 5;
        if (value >= 100) {
            value = 100;
            clearInterval(progressTimer);
            progressTimer = null;
            log('success', '进度完成');
        }
        bar.style.width = value + '%';
        label.textContent = value + '%';
    }, 60);
}

function toggleAccordion(el) {
    el.classList.toggle('open');
}

// ==================== 打开数据 ====================

function openData() {
    var raw = api('getOpenData');
    return j(raw) || {};
}

function openFilePath() {
    var data = openData();
    if (data.filePath) return data.filePath;
    if (data.files && data.files.length && data.files[0].filePath) {
        return data.files[0].filePath;
    }
    return null;
}

function initOpenData() {
    var data = openData();
    var hint = document.getElementById('openDataHint');
    var badge = document.getElementById('modeBadge');
    var result = document.getElementById('openDataResult');
    var path = openFilePath();

    if (path) {
        if (badge) {
            badge.textContent = '文件模式';
            badge.className = 'uin-badge uin-badge-success';
        }
        if (hint) {
            hint.className = 'uin-alert uin-alert-info';
            hint.textContent = '已接收到文件：' + (data.name || path);
        }
        if (result) result.textContent = JSON.stringify(data, null, 2);
        log('success', '收到投递文件: ' + path);
    } else {
        if (badge) {
            badge.textContent = '直接打开';
            badge.className = 'uin-badge';
        }
        if (hint) {
            hint.className = 'uin-alert uin-alert-warning';
            hint.textContent = '直接打开模式：没有收到文件，界面照常可用。';
        }
        if (result) result.textContent = '（无投递数据）';
        log('info', '直接打开，无投递数据');
    }
}

function loadOpenFile() {
    var path = openFilePath();
    var result = document.getElementById('openDataResult');
    if (!path) {
        result.textContent = '没有可读取的文件';
        return;
    }
    var text = api('readFile', path);
    if (text === null || typeof text === 'undefined') {
        result.textContent = '读取失败（文件可能为空或不可读）';
        return;
    }
    result.textContent = String(text).slice(0, 2000);
    log('success', '已读取 ' + Math.min(String(text).length, 2000) + ' 字符');
}

function focusOpenFile() {
    var path = openFilePath();
    if (!path) {
        toast('当前不是文件模式');
        return;
    }
    finish({ refresh: true, focus: path, message: '已处理：' + (openData().name || '') });
    toast('回执已发送，返回后会自动定位');
}

// ==================== 文件 ====================

function fileName() {
    return document.getElementById('fileName').value.trim() || 'demo.txt';
}

function writeDemoFile() {
    var ok = api('writeFile', fileName(), document.getElementById('fileContent').value);
    document.getElementById('fileResult').textContent = ok === true ? '写入成功: ' + fileName() : '写入失败';
    log(ok === true ? 'success' : 'error', 'writeFile -> ' + ok);
}

function readDemoFile() {
    var text = api('readFile', fileName());
    document.getElementById('fileResult').textContent =
        (text === null || typeof text === 'undefined') ? '读取失败' : String(text);
}

function listDemoFiles() {
    var raw = api('listFiles');
    var list = j(raw);
    document.getElementById('fileResult').textContent = list ? JSON.stringify(list, null, 2) : (raw || '[]');
}

function showDataDir() {
    var dir = api('getPluginDataDir');
    var badge = document.getElementById('storageBadge');
    if (badge) {
        badge.textContent = dir ? '可直接读写' : '未知';
        badge.className = 'uin-badge ' + (dir ? 'uin-badge-success' : 'uin-badge-warning');
    }
    var result = document.getElementById('storageResult');
    if (result) {
        result.textContent = dir ? String(dir) : '（浏览器预览没有插件数据目录）';
    }
    return dir;
}

// ==================== 网络 ====================

function refreshNetwork() {
    var info = j(api('getNetworkInfo'));
    document.getElementById('networkResult').textContent =
        info ? JSON.stringify(info, null, 2) : '不可用';
}

function httpDemo() {
    var url = document.getElementById('httpUrl').value.trim();
    var out = document.getElementById('httpResult');
    out.textContent = '请求中…';
    apiCallback('httpGet', url, function (res) {
        out.textContent = JSON.stringify(res, null, 2).slice(0, 3000);
        log(res.success === false ? 'error' : 'success', 'GET ' + url);
    });
}

function pingDemo() {
    var url = document.getElementById('httpUrl').value.trim();
    var host = url.replace(/^https?:\/\//, '').split('/')[0];
    var out = document.getElementById('httpResult');
    out.textContent = 'Ping ' + host + ' …';
    apiCallback('ping', host, function (res) {
        out.textContent = JSON.stringify(res, null, 2);
    });
}

function refreshBackend() {
    var status = api('getBackendStatus');
    document.getElementById('backendResult').textContent = status || '未配置后端';
}

// ==================== 5.txt 第 6 条：内置文件选择器 ====================

/**
 * 选择单个文件。mime 例如 "任意类型" 或 "application/zip"。
 * callback(res: {ok: boolean, uri: string|null, error?: string})
 */
function pickFile(mime, callback) {
    var done = callback;
    var id = 'cb_' + Date.now() + '_' + Math.floor(Math.random() * 10000);
    window.UINPluginCallbacks = window.UINPluginCallbacks || {};
    var timer = setTimeout(function () {
        if (window.UINPluginCallbacks[id]) {
            delete window.UINPluginCallbacks[id];
            done({ ok: false, error: 'timeout' });
        }
    }, 20000);
    window.UINPluginCallbacks[id] = function (raw) {
        clearTimeout(timer);
        delete window.UINPluginCallbacks[id];
        done(j(raw) || { ok: false, error: 'no_response' });
    };
    api('callHost', 'pickFile', JSON.stringify({callbackId: id, mime: mime}));
}

/**
 * 选择多个文件。mimes 例如 ["任意类型", "application/zip"]。
 * callback(res: {ok: boolean, uri: string|null, error?: string})
 */
function pickFiles(mimes, callback) {
    var done = callback;
    var id = 'cb_' + Date.now() + '_' + Math.floor(Math.random() * 10000);
    window.UINPluginCallbacks = window.UINPluginCallbacks || {};
    var timer = setTimeout(function () {
        if (window.UINPluginCallbacks[id]) {
            delete window.UINPluginCallbacks[id];
            done({ ok: false, error: 'timeout' });
        }
    }, 20000);
    window.UINPluginCallbacks[id] = function (raw) {
        clearTimeout(timer);
        delete window.UINPluginCallbacks[id];
        done(j(raw) || { ok: false, error: 'no_response' });
    };
    api('callHost', 'pickFiles', JSON.stringify({callbackId: id, mimes: mimes}));
}

/** 选择目录。callback(res: {ok: boolean, uri: string|null, error?: string}) */
function pickDirectory(callback) {
    var done = callback;
    var id = 'cb_' + Date.now() + '_' + Math.floor(Math.random() * 10000);
    window.UINPluginCallbacks = window.UINPluginCallbacks || {};
    var timer = setTimeout(function () {
        if (window.UINPluginCallbacks[id]) {
            delete window.UINPluginCallbacks[id];
            done({ ok: false, error: 'timeout' });
        }
    }, 20000);
    window.UINPluginCallbacks[id] = function (raw) {
        clearTimeout(timer);
        delete window.UINPluginCallbacks[id];
        done(j(raw) || { ok: false, error: 'no_response' });
    };
    api('callHost', 'pickDirectory', JSON.stringify({callbackId: id}));
}

/** 保存文件。suggestedName 建议文件名，mime 例如 "text/plain"。callback(res: {ok: boolean, uri: string|null, error?: string}) */
function saveFile(suggestedName, mime, callback) {
    var done = callback;
    var id = 'cb_' + Date.now() + '_' + Math.floor(Math.random() * 10000);
    window.UINPluginCallbacks = window.UINPluginCallbacks || {};
    var timer = setTimeout(function () {
        if (window.UINPluginCallbacks[id]) {
            delete window.UINPluginCallbacks[id];
            done({ ok: false, error: 'timeout' });
        }
    }, 20000);
    window.UINPluginCallbacks[id] = function (raw) {
        clearTimeout(timer);
        delete window.UINPluginCallbacks[id];
        done(j(raw) || { ok: false, error: 'no_response' });
    };
    api('callHost', 'saveFile', JSON.stringify({callbackId: id, name: suggestedName, mime: mime}));
}

window._onBackendReady = function (port) {
    var el = document.getElementById('backendResult');
    if (el) el.textContent = '后端就绪，端口 ' + port;
    log('success', '后端就绪: ' + port);
};

// ==================== 设备 ====================

function deviceRow(label, value) {
    return '<div class="uin-list-item"><div class="uin-grow">' +
        '<div class="uin-list-title">' + label + '</div>' +
        '<div class="uin-list-sub">' + value + '</div></div></div>';
}

function initDevice() {
    var list = document.getElementById('deviceList');
    if (!list) return;
    var model = api('getDeviceModel') || '-';
    var android = api('getAndroidVersion') || '-';
    var apiLevel = api('getApiLevel');
    var app = api('getAppVersion') || '-';
    list.innerHTML =
        deviceRow('型号', model) +
        deviceRow('Android', android + '（API ' + apiLevel + '）') +
        deviceRow('宿主版本', app) +
        deviceRow('插件版本', api('getPluginVersion') || '-');

    var dark = api('isDarkMode');
    var badge = document.getElementById('themeBadge');
    if (badge) badge.textContent = dark === true ? '深色' : (dark === false ? '浅色' : '未知');
}

function demoVibrate() {
    api('vibrate', '100');
    log('info', '震动 100ms');
}

function demoCopy() {
    var ok = api('setClipboard', 'Hello from ' + (api('getPluginInfo') ? 'UIN Tool plugin' : 'plugin'));
    toast(ok === true ? '已复制' : '复制失败');
}

function demoPaste() {
    var text = api('getClipboard');
    document.getElementById('deviceResult').textContent = text || '（剪贴板为空）';
}

function demoShare() {
    api('callHost', 'share', '来自 UIN Tool 插件的分享内容');
    log('info', 'share 已调用');
}

// ==================== 启动 ====================

document.addEventListener('DOMContentLoaded', function () {
    initTabs();
    log('info', '插件页面已加载');
    log(hasBridge() ? 'success' : 'warning', hasBridge() ? 'UINPlugin 桥可用' : 'UINPlugin 桥不可用（浏览器预览）');
    initOpenData();
    initDevice();
    showDataDir();
    refreshNetwork();
    refreshBackend();
});
