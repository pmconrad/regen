# Release Notes for ReGen

## 0.2.0

* Default attachment type is now "Supplement"
* Added "cancel" subcommand
* Reference number now defaults to "-"

### Changes to YAML file contents!!!

* BREAKING `buyer.yaml`: "uriUniversalCommunication" -> "uriUniversalCommunicationId"
* BREAKING `seller.yaml`: "id" and "schemeId" have moved into a common "schemedId" container
* BREAKING yaml files don't support "!Typename" anymore
* `buyer.yaml`: "debitDetails" now has optional members "paymentMeansCode" and "paymentMeansInformation" defaulting to "59" and "SEPA direct debit" respectively, which preserves previous behaviour

## 0.1.0

Initial release
