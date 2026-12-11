(() => {
  'use strict';
  const root = 'https://github.com/socrateslever1/phonebox/releases/download/';
  const api = 'https://api.github.com/repos/socrateslever1/phonebox/releases?per_page=100';
  const $ = id => document.getElementById(id);
  const version = /^\d{1,6}\.\d{1,6}\.\d{1,6}$/;
  const newer = (a, b) => {
    const aa = a.split('.').map(Number), bb = b.split('.').map(Number);
    for (let i = 0; i < 3; i++) if (aa[i] !== bb[i]) return bb[i] - aa[i];
    return 0;
  };
  function asset(release, name) {
    const url = root + release.tag_name + '/' + name;
    return (Array.isArray(release.assets) ? release.assets : []).some(a => a.name === name && a.browser_download_url === url && a.state !== 'new') ? url : null;
  }
  function candidates(releases, prefix, preview) {
    return releases.filter(r => r && r.draft === false && r.prerelease === preview &&
      typeof r.tag_name === 'string' && r.tag_name.startsWith(prefix) && version.test(r.tag_name.slice(prefix.length)))
      .map(r => ({ release: r, v: r.tag_name.slice(prefix.length) }))
      .sort((a,b) => newer(a.v,b.v));
  }
  function link(id, url, label) {
    const el = $(id);
    el.href = url;
    if (label) el.textContent = label;
    el.hidden = false;
  }
  let busy = false;
  async function refresh() {
    if (busy) return;
    busy = true;
    $('refresh-downloads').disabled = true;
    $('download-status').textContent = 'Consultando releases oficiais…';
    const controller = new AbortController();
    const deadline = setTimeout(() => controller.abort(), 8000);
    try {
      const response = await fetch(api, { signal: controller.signal, credentials: 'omit', cache: 'no-store', headers: { Accept: 'application/vnd.github+json' } });
      if (!response.ok) throw Error('HTTP ' + response.status);
      const list = await response.json();
      if (!Array.isArray(list)) throw Error('Resposta inválida');
      for (const {release:r,v} of candidates(list,'windows-v',true)) {
        if (newer(v,'0.9.31') > 0) continue;
        const setup=asset(r,'PhoneBox-'+v+'-win-x64-setup.exe'), zip=asset(r,'PhoneBoxAgent-'+v+'-win-x64.zip'), sums=asset(r,'SHA256SUMS-'+v+'.txt');
        if (!setup || !zip || !sums) continue;
        link('win-setup',setup); link('win-zip',zip); link('win-sums',sums);
        $('win-version').textContent=v+' · pré-release Windows; consulte as notas sobre assinatura.';
        break;
      }
      for (const {release:r,v} of candidates(list,'v',false)) {
        const apk=asset(r,'PhoneBox-'+v+'.apk'), sums=asset(r,'SHA256SUMS-'+v+'.txt'), signature=asset(r,'signature.txt');
        if (!apk || !sums || !signature) continue;
        link('android-apk',apk,'Baixar APK de produção'); link('android-sums',sums);
        $('android-status').textContent=v+' · release Android de produção com comprovante de assinatura.';
        break;
      }
      for (const {release:r,v} of candidates(list,'android-test-v',true)) {
        const apk=asset(r,'PhoneBox-'+v+'-test.apk'), sums=asset(r,'SHA256SUMS-'+v+'-test.txt');
        if (!apk || !sums) continue;
        link('preview-apk',apk,'Baixar APK de avaliação'); link('preview-sums',sums);
        $('preview-status').textContent=v+' · assinatura de teste, não permanente; não use como atualização da produção.';
        break;
      }
      const platforms=['linux-x64','linux-arm64','osx-arm64','osx-x64'];
      for (const {release:r,v} of candidates(list,'desktop-test-v',true)) {
        const sums=asset(r,'SHA256SUMS-'+v+'.txt');
        const urls=platforms.map(rid=>asset(r,'PhoneBoxAgent-'+v+'-'+rid+'.zip'));
        if (!sums || urls.some(url=>!url)) continue;
        platforms.forEach((rid,i)=>link(rid,urls[i]));
        link('desktop-sums',sums);
        $('desktop-status').textContent=v+' · pacotes de avaliação Linux/macOS; macOS não notarizado.';
        break;
      }
      $('download-status').textContent='Consulta concluída. Apenas arquivos identificados no repositório oficial são apresentados.';
    } catch (_) {
      $('download-status').textContent='Consulta indisponível. Os links de referência continuam disponíveis; consulte a página de releases.';
    } finally {
      clearTimeout(deadline); busy=false; $('refresh-downloads').disabled=false;
    }
  }
  $('refresh-downloads').addEventListener('click',refresh);
  if (location.hostname === 'socrateslever1.github.io') refresh();
})();
