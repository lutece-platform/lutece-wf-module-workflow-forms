/*
 * Copyright (c) 2002-2026, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.workflow.modules.forms.web.task;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.text.StringEscapeUtils;

import fr.paris.lutece.plugins.workflow.modules.forms.business.EditFormResponseConfigValue;
import fr.paris.lutece.util.ReferenceItem;
import fr.paris.lutece.util.ReferenceList;

/**
 * Labels of the configuration screens of the edition tasks, ready to be written in HTML.
 *
 * The titles come from the forms and the values from what an administrator typed: some are stored with HTML entities, others as plain text. Each label
 * is decoded, then escaped once, so that both read the same and none is interpreted as HTML. The select macro of the core writes its labels as they are,
 * so the lists it receives are escaped here too.
 */
final class ConfigLabels
{
    static final String MARK_MAPPING_LABELS = "mapping_labels";
    static final String KEY_FORM = "form";
    static final String KEY_STEP = "step";
    static final String KEY_QUESTION = "question";
    static final String KEY_CODE = "code";
    static final String KEY_RESPONSE = "response";

    private ConfigLabels( )
    {
    }

    /**
     * A label ready to be written in HTML
     *
     * @param strLabel
     *            the label, plain or holding HTML entities
     * @return the label escaped once, empty for none
     */
    static String html( String strLabel )
    {
        return strLabel == null ? "" : StringEscapeUtils.escapeHtml4( StringEscapeUtils.unescapeHtml4( strLabel ) );
    }

    /**
     * A copy of a list whose labels are ready to be written in HTML
     *
     * @param list
     *            the list, may be null
     * @return the copy, null for none
     */
    static ReferenceList escaped( ReferenceList list )
    {
        if ( list == null )
        {
            return null;
        }

        ReferenceList listEscaped = new ReferenceList( );

        for ( ReferenceItem item : list )
        {
            ReferenceItem itemEscaped = new ReferenceItem( );
            itemEscaped.setCode( item.getCode( ) );
            itemEscaped.setName( html( item.getName( ) ) );
            itemEscaped.setChecked( item.isChecked( ) );
            listEscaped.add( itemEscaped );
        }

        return listEscaped;
    }

    /**
     * The labels of the configured values, by identifier of the value. A form, step or question removed since has no label: the screen describes it
     * as removed.
     *
     * @param listConfigValues
     *            the configured values
     * @return for each value, its labels ready to be written in HTML
     */
    static Map<String, Map<String, String>> mappingLabels( List<EditFormResponseConfigValue> listConfigValues )
    {
        Map<String, Map<String, String>> mapLabels = new HashMap<>( );

        for ( EditFormResponseConfigValue configValue : listConfigValues )
        {
            Map<String, String> labels = new HashMap<>( );
            labels.put( KEY_CODE, html( configValue.getCode( ) ) );
            labels.put( KEY_RESPONSE, html( configValue.getResponse( ) ) );

            if ( configValue.getForm( ) != null )
            {
                labels.put( KEY_FORM, html( configValue.getForm( ).getTitle( ) ) );
            }
            if ( configValue.getStep( ) != null )
            {
                labels.put( KEY_STEP, html( configValue.getStep( ).getTitle( ) ) );
            }
            if ( configValue.getQuestion( ) != null )
            {
                labels.put( KEY_QUESTION, html( configValue.getQuestion( ).getTitle( ) ) );
            }

            mapLabels.put( String.valueOf( configValue.getIdConfigValue( ) ), labels );
        }

        return mapLabels;
    }
}
