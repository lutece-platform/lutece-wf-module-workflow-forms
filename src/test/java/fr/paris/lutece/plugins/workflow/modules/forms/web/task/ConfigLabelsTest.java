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

import java.util.Arrays;
import java.util.Map;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.workflow.modules.forms.business.EditFormResponseConfigValue;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.util.ReferenceList;

/**
 * Labels of the configuration screens of the edition tasks
 */
public class ConfigLabelsTest extends LuteceTestCase
{
    /**
     * A plain label and a label stored with HTML entities read the same once escaped, and markup is never interpreted
     */
    public void testHtml( )
    {
        assertEquals( "Nom d'usage", ConfigLabels.html( "Nom d'usage" ) );
        assertEquals( "Nom d'usage", ConfigLabels.html( "Nom d&#39;usage" ) );
        assertEquals( "&lt;b&gt;titre&lt;/b&gt;", ConfigLabels.html( "<b>titre</b>" ) );
        // the apostrophe needs no escaping in an element or a double-quoted attribute, the double quote does
        assertEquals( "&quot;x&quot;", ConfigLabels.html( "\"x\"" ) );
        assertEquals( "", ConfigLabels.html( null ) );
    }

    /**
     * The lists given to the select macro of the core keep their codes and get escaped labels
     */
    public void testEscapedList( )
    {
        ReferenceList list = new ReferenceList( );
        list.addItem( "1", "<script>x</script>" );
        list.addItem( "2", "l&#39;\u00e9tape" );

        ReferenceList listEscaped = ConfigLabels.escaped( list );

        assertEquals( "1", listEscaped.get( 0 ).getCode( ) );
        assertEquals( "&lt;script&gt;x&lt;/script&gt;", listEscaped.get( 0 ).getName( ) );
        assertEquals( "l'&eacute;tape", listEscaped.get( 1 ).getName( ) );
        assertNull( ConfigLabels.escaped( null ) );
    }

    /**
     * A configured value whose form, step or question was removed has no label for it: the screen describes it as removed
     */
    public void testMappingLabels( )
    {
        EditFormResponseConfigValue configValue = new EditFormResponseConfigValue( );
        configValue.setIdConfigValue( 7 );
        configValue.setCode( "code<1>" );
        configValue.setResponse( "<img src=x>" );
        Form form = new Form( );
        form.setTitle( "Formulaire d&#39;essai" );
        configValue.setForm( form );
        Question question = new Question( );
        question.setTitle( "Question" );
        configValue.setQuestion( question );

        Map<String, Map<String, String>> mapLabels = ConfigLabels.mappingLabels( Arrays.asList( configValue ) );
        Map<String, String> labels = mapLabels.get( "7" );

        assertEquals( "code&lt;1&gt;", labels.get( ConfigLabels.KEY_CODE ) );
        assertEquals( "&lt;img src=x&gt;", labels.get( ConfigLabels.KEY_RESPONSE ) );
        assertEquals( "Formulaire d'essai", labels.get( ConfigLabels.KEY_FORM ) );
        assertEquals( "Question", labels.get( ConfigLabels.KEY_QUESTION ) );
        assertFalse( labels.containsKey( ConfigLabels.KEY_STEP ) );
    }
}
