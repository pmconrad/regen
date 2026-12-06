/* (C) 2026 Peter Conrad <conrad@quisquis.de>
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
import org.mustangproject.LegalOrganisation;

import javax.annotation.Nullable;

@Getter
@Setter
public class LegalOrganization {
    @Nullable private SchemeId schemedId;
    @Nullable private String tradingBusinessName;

    public LegalOrganisation get() {
        return new LegalOrganisation(schemedId == null ? null : schemedId.get(), tradingBusinessName);
    }
}
