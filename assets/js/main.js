(function () {
  'use strict';

  var $ = function (selector, root) {
    return (root || document).querySelector(selector);
  };
  var $$ = function (selector, root) {
    return Array.prototype.slice.call((root || document).querySelectorAll(selector));
  };

  var prefersReducedMotion = window.matchMedia &&
    window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  var header = $('#site-header');
  var navToggle = $('.nav-toggle');
  var navScrim = $('.nav-scrim');
  var mobileNav = $('#mobile-nav');
  var toTop = $('#to-top');
  var toast = $('#toast');
  var toastText = $('#toast-text');

  /* ---------- Header + back-to-top ---------- */
  function updateScrollUI() {
    var y = window.scrollY || window.pageYOffset;
    if (header) header.classList.toggle('is-scrolled', y > 14);
    if (toTop) toTop.classList.toggle('is-visible', y > 760);
  }
  window.addEventListener('scroll', updateScrollUI, { passive: true });
  updateScrollUI();

  /* ---------- Mobile navigation ---------- */
  function setNav(open) {
    if (!header || !navToggle) return;
    header.classList.toggle('nav-open', open);
    navToggle.setAttribute('aria-expanded', open ? 'true' : 'false');
    navToggle.setAttribute('aria-label', open ? 'إغلاق قائمة التنقل' : 'فتح قائمة التنقل');
    document.body.classList.toggle('nav-open', open);
  }

  if (navToggle) {
    navToggle.addEventListener('click', function () {
      setNav(!header.classList.contains('nav-open'));
    });
  }
  if (navScrim) {
    navScrim.addEventListener('click', function () { setNav(false); });
  }
  if (mobileNav) {
    mobileNav.addEventListener('click', function (event) {
      if (event.target.closest('a')) setNav(false);
    });
  }
  document.addEventListener('keydown', function (event) {
    if (event.key === 'Escape' && header && header.classList.contains('nav-open')) {
      setNav(false);
      if (navToggle) navToggle.focus();
    }
  });
  document.addEventListener('click', function (event) {
    if (!header || !header.classList.contains('nav-open')) return;
    if (header.contains(event.target) || (navScrim && navScrim.contains(event.target))) return;
    setNav(false);
  });
  window.addEventListener('resize', function () {
    if (window.innerWidth > 980) setNav(false);
  });

  /* ---------- Reveal on scroll ---------- */
  var revealItems = $$('.reveal');
  if ('IntersectionObserver' in window && !prefersReducedMotion) {
    var revealObserver = new IntersectionObserver(function (entries, observer) {
      entries.forEach(function (entry) {
        if (!entry.isIntersecting) return;
        entry.target.classList.add('is-visible');
        observer.unobserve(entry.target);
      });
    }, { threshold: 0.12, rootMargin: '0px 0px -7% 0px' });
    revealItems.forEach(function (item) { revealObserver.observe(item); });
  } else {
    revealItems.forEach(function (item) { item.classList.add('is-visible'); });
  }

  /* ---------- Active navigation link ---------- */
  var navLinks = $$('.main-nav a');
  if (navLinks.length && 'IntersectionObserver' in window) {
    var linkBySection = {};
    navLinks.forEach(function (link) {
      var id = (link.getAttribute('href') || '').replace('#', '');
      var section = document.getElementById(id);
      if (section) linkBySection[id] = link;
    });
    var navObserver = new IntersectionObserver(function (entries) {
      entries.forEach(function (entry) {
        if (!entry.isIntersecting) return;
        navLinks.forEach(function (link) { link.classList.remove('is-active'); });
        var active = linkBySection[entry.target.id];
        if (active) active.classList.add('is-active');
      });
    }, { rootMargin: '-30% 0px -55% 0px', threshold: 0 });
    Object.keys(linkBySection).forEach(function (id) {
      navObserver.observe(document.getElementById(id));
    });
  }

  /* ---------- Copy checksum ---------- */
  function fallbackCopy(text) {
    var area = document.createElement('textarea');
    area.value = text;
    area.setAttribute('readonly', '');
    area.style.position = 'fixed';
    area.style.top = '-1000px';
    area.style.opacity = '0';
    document.body.appendChild(area);
    area.select();
    var copied = false;
    try { copied = document.execCommand('copy'); } catch (error) { copied = false; }
    document.body.removeChild(area);
    return copied;
  }

  $$('.copy-btn').forEach(function (button) {
    button.addEventListener('click', function () {
      var value = button.getAttribute('data-copy') || '';
      var label = button.querySelector('span');
      var oldLabel = label ? label.textContent : '';
      var done = function () {
        button.classList.add('is-copied');
        if (label) label.textContent = 'تم النسخ';
        window.clearTimeout(button._copyTimer);
        button._copyTimer = window.setTimeout(function () {
          button.classList.remove('is-copied');
          if (label) label.textContent = oldLabel;
        }, 2200);
      };
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(value).then(done).catch(function () {
          if (fallbackCopy(value)) done();
        });
      } else if (fallbackCopy(value)) {
        done();
      }
    });
  });

  /* ---------- Download toast ---------- */
  var toastTimer;
  function showToast(message) {
    if (!toast || !toastText) return;
    toastText.textContent = message;
    toast.classList.add('is-visible');
    window.clearTimeout(toastTimer);
    toastTimer = window.setTimeout(function () {
      toast.classList.remove('is-visible');
    }, 4500);
  }
  $$('[data-download-apk]').forEach(function (link) {
    link.addEventListener('click', function () {
      showToast('بدأ تحميل Hyper Browser 1.0.1 — APK');
    });
  });

  /* ---------- Back to top ---------- */
  if (toTop) {
    toTop.addEventListener('click', function () {
      window.scrollTo({ top: 0, behavior: prefersReducedMotion ? 'auto' : 'smooth' });
    });
  }

  /* ---------- Gallery lightbox ---------- */
  var screenCards = $$('[data-screen]');
  var lightbox = $('#lightbox');
  var lightboxImage = $('#lightbox-image');
  var lightboxTitle = $('#lightbox-title');
  var lightboxDesc = $('#lightbox-desc');
  var lightboxCount = $('#lightbox-count');
  var lightboxClose = $('#lightbox-close');
  var lightboxPrev = $('#lightbox-prev');
  var lightboxNext = $('#lightbox-next');
  var currentScreen = 0;
  var lastTrigger = null;

  function setLightboxContent(index) {
    if (!screenCards.length || !lightboxImage) return;
    currentScreen = (index + screenCards.length) % screenCards.length;
    var card = screenCards[currentScreen];
    var sourceImage = card.querySelector('img');
    if (!sourceImage) return;

    lightboxImage.src = card.getAttribute('data-img') || sourceImage.currentSrc || sourceImage.src;
    lightboxImage.alt = sourceImage.alt || '';
    lightboxImage.width = sourceImage.getAttribute('width') || sourceImage.naturalWidth || 250;
    lightboxImage.height = sourceImage.getAttribute('height') || sourceImage.naturalHeight || 534;
    if (lightboxTitle) lightboxTitle.textContent = card.getAttribute('data-title') || '';
    if (lightboxDesc) lightboxDesc.textContent = card.getAttribute('data-desc') || '';
    if (lightboxCount) {
      lightboxCount.textContent = String(currentScreen + 1).padStart(2, '0') + ' / ' + String(screenCards.length).padStart(2, '0');
    }
  }

  function openLightbox(index, trigger) {
    if (!lightbox) return;
    lastTrigger = trigger || document.activeElement;
    setLightboxContent(index);
    if (typeof lightbox.showModal === 'function') {
      if (!lightbox.open) lightbox.showModal();
    } else {
      lightbox.setAttribute('open', '');
    }
    document.body.classList.add('lightbox-open');
    if (lightboxClose) {
      window.setTimeout(function () { lightboxClose.focus(); }, 30);
    }
  }

  function closeLightbox() {
    if (!lightbox) return;
    if (typeof lightbox.close === 'function' && lightbox.open) {
      lightbox.close();
    } else {
      lightbox.removeAttribute('open');
      document.body.classList.remove('lightbox-open');
    }
    if (lastTrigger && typeof lastTrigger.focus === 'function') {
      lastTrigger.focus();
    }
  }

  $$('.screen-media').forEach(function (button, index) {
    button.addEventListener('click', function () {
      openLightbox(index, button);
    });
  });

  if (lightboxClose) lightboxClose.addEventListener('click', closeLightbox);
  if (lightboxPrev) {
    lightboxPrev.addEventListener('click', function () {
      setLightboxContent(currentScreen - 1);
    });
  }
  if (lightboxNext) {
    lightboxNext.addEventListener('click', function () {
      setLightboxContent(currentScreen + 1);
    });
  }
  if (lightbox) {
    lightbox.addEventListener('click', function (event) {
      if (event.target === lightbox) closeLightbox();
    });
    lightbox.addEventListener('close', function () {
      document.body.classList.remove('lightbox-open');
      if (lastTrigger && typeof lastTrigger.focus === 'function') lastTrigger.focus();
    });
    lightbox.addEventListener('keydown', function (event) {
      if (event.key === 'ArrowLeft') {
        event.preventDefault();
        setLightboxContent(currentScreen + 1);
      } else if (event.key === 'ArrowRight') {
        event.preventDefault();
        setLightboxContent(currentScreen - 1);
      }
    });
  }
})();
