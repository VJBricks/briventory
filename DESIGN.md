# Briventory — UI Design Specification

The interface of Briventory, adapted from the design of GAPS² to a **glassmorphism** style: content sits on frosted,
translucent panels floating over a colourful background inspired by the classic brick colours. Every template and
style follows this document; a deviation is either fixed or written here first.

The implementation lives in `assets/sass/` (tokens, background, glass, layout, components) and in the layouts of
`app/views/templates/`.

---

## 1. Principles

- **Glass over colour**: a calm, colourful background; the information is always on a translucent panel that blurs
  it. Panels never stack more than two levels (a modal or a menu over a card).
- **Bootstrap first**: Bootstrap 5 components, utilities and colour modes; Briventory only themes them. A new
  component is a Bootstrap component before it is a custom one.
- **Legibility over effect**: text keeps a contrast of at least 4.5:1 against the panel it sits on, whatever the
  background behind it (§8).
- **No inline style, no CDN** (AGENTS.md, §10): every style is a class of `assets/sass/`, every file is served by the
  application.

## 2. Layouts

### 2.1 Foundation (`templates/main`)

```
<html data-bs-theme="light|dark">
  <body class="page-background d-flex flex-column">   <!-- the coloured background, fixed -->
    @content                                         <!-- signedin, lite or error -->
    <footer class="app-footer glass mt-auto">…</footer>
  </body>
</html>
```

`main` loads `css/main.css` and the module `js/main.js` on every page, then the styles and modules a page adds.

### 2.2 Signed-in pages (`templates/signedin`)

```
<header class="app-topbar glass navbar">  brand · menu toggle (< lg) · search · account
<div class="d-flex">
  <nav class="app-sidebar offcanvas-lg offcanvas-start">   column from lg, offcanvas panel below
  <main class="app-content"><div class="container-fluid page-width">@content</div></main>
</div>
```

### 2.3 Width

Content is bounded to **100 rem** (`.page-width`) on large screens; the background stays full width.

### 2.4 Grid and cards

Bootstrap's grid (`row row-cols-1 row-cols-md-3 g-3`), equal-height cards (`card h-100`) with header, body and an
right-aligned footer holding the actions.

### 2.5 Public pages (`templates/lite`)

The logo and name of Briventory, centred, above **one** glass panel (`.lite-panel`, at most 48 rem wide) holding the
page: sign-in, sign-up, status, credits.

### 2.6 Error pages (`templates/error`)

A lite page whose panel centres the explanation and the status code (`.error-code`), very large, in the red-to-yellow
brand gradient.

## 3. Navigation

- The navigation is the sidebar of `signedin`: groups under small uppercase headings (`.sidebar-heading`), links with
  a fixed-width Font Awesome icon, medium weight (500), the hover and the active link on a stronger glass background.
- From the large breakpoint (992 px) on, the sidebar is a sticky glass column; below, an offcanvas panel opened by the
  menu button of the top bar.
- Groups: home; inventory (items, part out, storage, settings); sync (BrickLink, Rebrickable, Brickset); tools; MOCs;
  orders and accounting; administration (administrators only); the account (activity, settings, and the sign-out: a
  form button posting its CSRF token, never a link).

## 4. Components

| Component | Rule |
|---|---|
| Panels | `.card`, `.accordion-item`, `.list-group-item` and `.glass` are glass panels (`--bv-glass-bg`); `.modal-content`, `.dropdown-menu`, `.offcanvas`, `.toast` use the stronger glass (`--bv-glass-bg-strong`) since they float over content |
| Radius | panels `1rem`, controls `0.5rem` |
| Buttons | Bootstrap buttons; primary action on the right of a card footer; destructive actions `btn-warning`/`btn-danger` behind a confirmation modal |
| Asynchronous cards | `data-async-card` (card), `data-async-form` (its form), `data-async-delete` (delete button), `data-async-flash` (submit button flashed green or red); while a request runs, `.spinner-overlay` covers the card |
| Badges | `text-bg-*` classes (e.g. the password strength: danger < 3, warning 3, success 4) |
| Tables | dense tables are hidden below `md` (`d-none d-md-block`), AGENTS.md §10.1 |
| Icons | Font Awesome Free (solid, regular, brands), `aria-hidden="true"`, with a visible or visually hidden label |

## 5. Background

`body.page-background`: four soft radial blobs of the brand colours (yellow top left, blue top right, red bottom right,
green bottom left) on a light (`#eef1f6`) or dark (`#0f1720`) base, fixed while the page scrolls. Their strength is
`--bv-blob-alpha` (0.55 light, 0.35 dark).

## 6. Responsive

| Breakpoint | Behaviour |
|---|---|
| < 576 px | top bar without the account name; one card per row |
| < 768 px | search hidden; dense tables hidden |
| < 992 px | sidebar as offcanvas panel |
| ≥ 992 px | sidebar as sticky column |
| ≥ 1600 px | content bounded to 100 rem |

## 7. Theme and tokens

The colour mode follows the system (`prefers-color-scheme`, `ts/lib/theme.ts` sets `data-bs-theme`).

| Token | Value | Use |
|---|---|---|
| `$brick-blue` | `#0055bf` | Bootstrap `primary` |
| `$brick-green` | `#237841` | `success` |
| `$brick-yellow` | `#f2cd37` | `warning`, background |
| `$brick-red` | `#c91a09` | `danger`, background |
| `$brick-dark` | `#1b2a34` | `dark` |
| `--bv-glass-bg` | white 60 % / slate 60 % | panels (light / dark) |
| `--bv-glass-bg-strong` | white 85 % / slate 88 % | floating panels |
| `--bv-glass-border` | white 70 % / white 12 % | 1 px panel border |
| `$glass-blur`, `$glass-saturate` | 16 px, 160 % | `backdrop-filter` |

## 8. Typography and accessibility

- The system font stack (`system-ui`, …): nothing is downloaded.
- Text on glass keeps a contrast of at least **4.5:1**: the panel opacities above are the minimum; a darker or more
  colourful background must not be introduced without raising them.
- `prefers-reduced-transparency: reduce` replaces every glass panel by the opaque body background, without blur.
- Every control has an accessible name (`aria-label` or a visually hidden text); the focus ring of Bootstrap is kept.
