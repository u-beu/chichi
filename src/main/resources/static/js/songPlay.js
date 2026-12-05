// "Discord 재생" 버튼: 음성채널 안내 + 재생 방식 선택 -> "들어갔어요" 확인 후 재생 요청(POST /api/playback).
(function () {
    const dialog = document.getElementById('play-dialog');
    const songLabel = document.getElementById('play-dialog-song');
    const toast = document.getElementById('toast');
    const csrfToken = document.querySelector('meta[name="_csrf"]').content;
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]').content;
    const TOAST_BY_MODE = {
        play: 'Discord로 재생을 요청했어요.',
        add: 'Discord 대기열에 추가를 요청했어요.'
    };
    let pendingSong = null;
    let toastTimer;

    function showToast(message) {
        toast.textContent = message;
        toast.classList.add('on');
        clearTimeout(toastTimer);
        toastTimer = setTimeout(() => toast.classList.remove('on'), 2400);
    }

    function selectedMode() {
        const checked = document.querySelector('input[name="play-mode"]:checked');
        return checked ? checked.value : 'play';
    }

    function requestPlayback(song, mode) {
        fetch('/api/playback', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                [csrfHeader]: csrfToken
            },
            body: JSON.stringify({title: song.title, uploader: song.uploader, videoId: song.videoId, mode})
        })
            .then((response) => {
                if (!response.ok) {
                    throw new Error('서버 응답 실패');
                }
                showToast(TOAST_BY_MODE[mode] || TOAST_BY_MODE.play);
            })
            .catch((err) => {
                console.error('재생 요청 중 오류:', err);
                showToast('재생 요청에 실패했어요.');
            });
    }

    // 카드의 곡 정보 (videoId로 직접 재생, 제목/가수는 fallback 검색어)
    function songOf(record) {
        const title = record.querySelector('.song-title');
        const uploader = record.querySelector('.song-uploader');
        return {
            videoId: record.dataset.videoId || null,
            title: title ? title.textContent.trim() : '',
            uploader: uploader ? uploader.textContent.trim() : ''
        };
    }

    // "가수 - 제목" 형식 (가수 정보가 없으면 제목만)
    function songLabelOf(record) {
        const title = record.querySelector('.song-title');
        const uploader = record.querySelector('.song-uploader');
        const parts = [uploader, title]
            .map((el) => (el ? el.textContent.trim() : ''))
            .filter((text) => text !== '');
        return parts.join(' - ');
    }

    // SSE로 추가되는 카드에도 동작하도록 이벤트 위임 사용
    document.addEventListener('click', (event) => {
        const playBtn = event.target.closest('.play-btn');
        if (!playBtn) {
            return;
        }
        const record = playBtn.closest('.record');
        pendingSong = record ? songOf(record) : null;
        songLabel.textContent = record ? songLabelOf(record) : '';
        document.querySelector('input[name="play-mode"][value="play"]').checked = true;
        dialog.showModal();
    });

    document.getElementById('play-dialog-cancel').addEventListener('click', () => {
        pendingSong = null;
        dialog.close();
    });

    document.getElementById('play-dialog-confirm').addEventListener('click', () => {
        const song = pendingSong;
        const mode = selectedMode();
        pendingSong = null;
        dialog.close();
        if (!song || !song.videoId || !song.title) {
            showToast('재생할 곡 정보를 찾을 수 없어요.');
            return;
        }
        requestPlayback(song, mode);
    });

    // 배경 클릭 시 닫기
    dialog.addEventListener('click', (event) => {
        if (event.target === dialog) {
            pendingSong = null;
            dialog.close();
        }
    });
})();
