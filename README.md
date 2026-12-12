# DISHA LABS

Official static product website for DISHA LABS.

**Live site:** https://disha-galal.github.io/disha-labs/

## Products

- [Disha FileKit](https://github.com/Disha-Galal/dishafile)
- [Disha Screen Translator](https://github.com/Disha-Galal/disha.screen.translator-)
- [Disha Pro Studio](https://github.com/Disha-Galal/disha-pro-studio)

**Launch Disha Pro Studio:** https://disha-pro-studio.disha-labs.workers.dev

## Development

Open `index.html` in a browser or serve the directory with any static server.
Product availability and release links are managed in `products.json`.

### Signed Android releases

Keep `downloadUrl` null until the public GitHub release asset has been downloaded, its signing certificate matched against the trusted certificate, and its SHA-256 checked. Then set `downloadUrl` to the exact repository release asset URL and add an entry to `releases` with `tag`, GitHub release page `url`, `status`, `status_ar`, the exact APK byte count in `sizeBytes`, the 64-character hexadecimal `sha256`, and `signed: true`. Attach the matching checksum file using the APK filename followed by `.sha256`. Update the availability fields and static fallback on the corresponding product page too. The site checks catalog consistency. Signature verification remains a release engineering step.
