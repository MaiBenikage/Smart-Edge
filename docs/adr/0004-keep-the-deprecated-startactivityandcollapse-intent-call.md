# 0004. Keep the deprecated startActivityAndCollapse(Intent) call

- Status: Accepted
- Date: 2026-11-12

- Context: `PanelTileService.startAction` uses a deprecated overload.
- Decision: keep it with a scoped `@SuppressLint`. Below API 34 it is the
  only overload that exists. `resourceConfigurations` is likewise not
  deprecated under AGP 8.3.2.
