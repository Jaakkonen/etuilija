package fi.jaakkonen.etuilija.hce

/**
 * Answers the payment directory (2PAY.SYS.DDF01), where S-Group terminals look for the bonus card.
 *
 * That AID belongs to the default payment app, so Android only routes it here while this service
 * is the preferred foreground service (see MainActivity). It is a separate service so the
 * always-on [UnifiedLoyaltyHceService] never competes for payment taps.
 */
class SBonusTapHceService : UnifiedLoyaltyHceService()
