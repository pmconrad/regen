/* (C) 2024,2026 Peter Conrad <conrad@quisquis.de>
 *
 * This file is part of ReGen.
 *
 * ReGen is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * ReGen is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Foobar.  If not, see <http://www.gnu.org/licenses/>.
 */
package it.cyrano.regen.data;

import lombok.Getter;
import lombok.Setter;

import javax.annotation.Nullable;
import java.math.BigDecimal;

@Getter
@Setter
public class Product {
    @Nullable private String name;
    @Nullable private String description;
    @Nullable private String unit;
    @Nullable private String sellerAssignedID;
    @Nullable private String buyerAssignedID;
    @Nullable private SchemeId globalID;
    @Nullable private BigDecimal VATPercent;
    @Nullable private boolean reverseCharge;
    @Nullable private boolean intraCommunitySupply;

    @Nullable private BigDecimal netPricePerUnit;
    @Nullable private BigDecimal grossPricePerUnit;

    public org.mustangproject.Product get() {
        var prod = new org.mustangproject.Product();
        prod.setName(name);
        prod.setDescription(description);
        prod.setUnit(unit);
        prod.setSellerAssignedID(sellerAssignedID);
        prod.setBuyerAssignedID(buyerAssignedID);
        prod.setVATPercent(VATPercent);
        if (reverseCharge) prod.setReverseCharge();
        if (intraCommunitySupply) prod.setIntraCommunitySupply();
        if (globalID != null) {
            prod.addGlobalID(globalID.get());
        }
        return prod;
    }
}
