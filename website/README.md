# rahulsharma333.github.io

Website for the Status Pocket Android app, served by GitHub Pages.

- `/` landing page
- `/privacy/` privacy policy (English), `/privacy/hi/` (Hindi) — use https://rahulsharma333.github.io/privacy/ in Play Console
- `/app-ads.txt` AdMob authorised sellers file

This folder lives in the StatusPocket repo under `website/` and is published with:

    git push pages $(git subtree split --prefix website main):main --force
