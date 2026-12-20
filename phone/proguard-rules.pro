# Project-specific R8 rules for dashq.
#
# The app uses no reflection of its own; R8 keeps manifest-referenced
# components (MainActivity, DashService, DashTileService,
# DashNotificationListener, DashWidgetProvider) automatically.
# Add rules here only if a release build breaks something.
