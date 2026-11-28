/* ===================================================================
   校园闲置集市 - 前端交互脚本
   1. 危险操作二次确认（data-confirm）
   2. 详情页图片画廊切换
   3. 发布页多图本地预览（最多 6 张）
   4. 留言回复定位
   =================================================================== */
(function () {
    'use strict';

    /* ---------- 1. 危险操作确认 ---------- */
    document.addEventListener('submit', function (e) {
        var form = e.target;
        var message = form.getAttribute('data-confirm');
        if (message && !window.confirm(message)) {
            e.preventDefault();
        }
    });

    document.addEventListener('click', function (e) {
        var btn = e.target.closest('[data-confirm]');
        if (btn && btn.tagName !== 'FORM' && !btn.closest('form')) {
            if (!window.confirm(btn.getAttribute('data-confirm'))) {
                e.preventDefault();
                e.stopPropagation();
            }
        }
    }, true);

    /* ---------- 2. 详情页图片切换 ---------- */
    var mainImage = document.getElementById('mainImage');
    var thumbs = document.querySelectorAll('.gallery-thumbs button');
    if (mainImage && thumbs.length) {
        thumbs.forEach(function (btn) {
            btn.addEventListener('click', function () {
                thumbs.forEach(function (b) { b.classList.remove('active'); });
                btn.classList.add('active');
                var src = btn.getAttribute('data-src');
                if (src) {
                    mainImage.setAttribute('src', src);
                }
            });
        });
    }

    /* ---------- 3. 发布页多图预览 ---------- */
    var fileInput = document.getElementById('fileInput');
    var previewBox = document.getElementById('previewBox');
    if (fileInput && previewBox) {
        fileInput.addEventListener('change', function () {
            previewBox.innerHTML = '';
            var files = Array.prototype.slice.call(fileInput.files).slice(0, 6);
            if (fileInput.files.length > 6) {
                window.alert('最多上传 6 张图片，已自动取前 6 张');
            }
            files.forEach(function (file) {
                if (!/^image\//.test(file.type)) {
                    return;
                }
                var reader = new FileReader();
                reader.onload = function (ev) {
                    var img = document.createElement('img');
                    img.src = ev.target.result;
                    img.style.cssText = 'width:74px;height:74px;object-fit:cover;border-radius:8px;border:1px solid #e9ebf0';
                    previewBox.appendChild(img);
                };
                reader.readAsDataURL(file);
            });
        });
    }

    /* ---------- 4. 留言回复 ---------- */
    var parentIdInput = document.getElementById('parentId');
    var replyTip = document.getElementById('replyTip');
    var replyName = document.getElementById('replyName');
    var msgContent = document.getElementById('msgContent');

    document.querySelectorAll('.reply-link').forEach(function (link) {
        link.addEventListener('click', function () {
            if (!parentIdInput || !msgContent) {
                window.location.href = '/auth/login';
                return;
            }
            parentIdInput.value = link.getAttribute('data-id');
            if (replyName) {
                replyName.textContent = link.getAttribute('data-name');
            }
            if (replyTip) {
                replyTip.style.display = 'block';
            }
            msgContent.focus();
            msgContent.scrollIntoView({ behavior: 'smooth', block: 'center' });
        });
    });

    var cancelReply = document.getElementById('cancelReply');
    if (cancelReply) {
        cancelReply.addEventListener('click', function () {
            if (parentIdInput) {
                parentIdInput.value = '';
            }
            if (replyTip) {
                replyTip.style.display = 'none';
            }
        });
    }

    /* ---------- 5. 提示信息 4 秒后自动淡出 ---------- */
    setTimeout(function () {
        document.querySelectorAll('.alert-success, .alert-error').forEach(function (el) {
            el.style.transition = 'opacity .5s';
            el.style.opacity = '0.65';
        });
    }, 4000);
})();
