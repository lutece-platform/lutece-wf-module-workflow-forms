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
package fr.paris.lutece.plugins.workflow.modules.forms.service.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.QuestionHome;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.EntryHome;
import fr.paris.lutece.plugins.genericattributes.business.EntryTypeHome;
import fr.paris.lutece.plugins.genericattributes.business.Field;
import fr.paris.lutece.plugins.genericattributes.business.FieldHome;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.IEntryTypeService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.util.ReferenceItem;
import fr.paris.lutece.util.ReferenceList;
import jakarta.inject.Inject;

/**
 * The answers offered for a technical code gather the choices of every form carrying it (LUT-36070)
 */
public class CodeAnswersTest extends LuteceTestCase
{
    private static final int ID_ENTRY_TYPE_RADIO = 1;
    private static final int ID_ENTRY_REMOVED = 987654321;

    @Inject
    private IEditFormResponseTaskService _service;

    private final List<Runnable> _cleanups = new ArrayList<>( );

    @AfterEach
    public void cleanUp( )
    {
        for ( int i = _cleanups.size( ) - 1; i >= 0; i-- )
        {
            _cleanups.get( i ).run( );
        }
        _cleanups.clear( );
    }

    /**
     * Two forms carry the code: their answers are gathered, and only the answers one form lacks carry the number of forms producing them
     */
    @Test
    public void testAnswersOfEveryFormAreGathered( )
    {
        String strCode = "code_answers_gathered";
        formWithQuestion( strCode, "yes", "Yes", "no", "No" );
        formWithQuestion( strCode, "yes", "Yes", "maybe", "Maybe" );

        CodeAnswers answers = _service.getAnswersByCode( strCode, Locale.ENGLISH );
        ReferenceList list = answers.getReferenceList( );

        assertEquals( 2, answers.getFormCount( ) );
        assertEquals( 4, list.size( ), list.toString( ) );
        assertEquals( "", list.get( 0 ).getCode( ) );
        assertEquals( "Yes", label( list, "yes" ) );
        assertTrue( label( list, "no" ).startsWith( "No" ) && label( list, "no" ).contains( "1/2" ), label( list, "no" ) );
        assertTrue( label( list, "maybe" ).startsWith( "Maybe" ) && label( list, "maybe" ).contains( "1/2" ), label( list, "maybe" ) );
    }

    /**
     * The same value labelled differently by two forms is flagged instead of showing one of the labels
     */
    @Test
    public void testDifferentLabelsOfOneValueAreFlagged( )
    {
        String strCode = "code_answers_label_conflict";
        formWithQuestion( strCode, "yes", "Yes" );
        formWithQuestion( strCode, "yes", "Agreed" );

        String strLabel = label( _service.getAnswersByCode( strCode, Locale.ENGLISH ).getReferenceList( ), "yes" );

        assertTrue( strLabel.startsWith( "Yes" ) && strLabel.contains( "2" ) && !strLabel.contains( "/2" ), strLabel );
    }

    /**
     * A choice with no value is left out, and a choice with no label is named by its value
     */
    @Test
    public void testChoiceWithoutValueIsLeftOutAndWithoutLabelShowsItsValue( )
    {
        String strCode = "code_answers_empty";
        formWithQuestion( strCode, "", "Empty value", "kept", null );

        ReferenceList list = _service.getAnswersByCode( strCode, Locale.ENGLISH ).getReferenceList( );

        assertEquals( 2, list.size( ), list.toString( ) );
        assertEquals( "kept", label( list, "kept" ) );
    }

    /**
     * A question carrying the code whose entry is gone says nothing about the forms: it is left out instead of failing the screen
     */
    @Test
    public void testOrphanQuestionIsLeftOut( )
    {
        String strCode = "code_answers_orphan";
        formWithQuestion( strCode, "yes", "Yes" );
        Question orphan = new Question( );
        orphan.setTitle( "orphan" );
        orphan.setCode( strCode );
        orphan.setColumnTitle( "column" );
        orphan.setIdEntry( ID_ENTRY_REMOVED );
        QuestionHome.create( orphan );
        _cleanups.add( ( ) -> QuestionHome.remove( orphan.getId( ) ) );

        CodeAnswers answers = _service.getAnswersByCode( strCode, Locale.ENGLISH );

        assertEquals( 1, answers.getFormCount( ) );
        assertEquals( "Yes", label( answers.getReferenceList( ), "yes" ) );
    }

    private static String label( ReferenceList list, String strValue )
    {
        for ( ReferenceItem item : list )
        {
            if ( strValue.equals( item.getCode( ) ) )
            {
                return item.getName( );
            }
        }
        return "(absent from " + list + ")";
    }

    /**
     * Creates a form with one step and one radio question carrying the code, with the given choices
     *
     * @param strCode
     *            the technical code
     * @param choices
     *            value, label, value, label...
     */
    private void formWithQuestion( String strCode, String... choices )
    {
        Form form = new Form( );
        form.setTitle( "CodeAnswersTest" );
        form.setBreadcrumbName( "forms.horizontalBreadcrumb" );
        FormHome.create( form );
        _cleanups.add( ( ) -> FormHome.remove( form.getId( ) ) );
        Step step = new Step( );
        step.setTitle( "step" );
        step.setIdForm( form.getId( ) );
        StepHome.create( step );
        _cleanups.add( ( ) -> StepHome.remove( step.getId( ) ) );
        Entry entry = new Entry( );
        entry.setTitle( "entry" );
        entry.setEntryType( EntryTypeHome.findByPrimaryKey( ID_ENTRY_TYPE_RADIO ) );
        entry.setIdResource( form.getId( ) );
        entry.setResourceType( "FORMS_FORM" );
        EntryHome.create( entry );
        _cleanups.add( ( ) -> EntryHome.remove( entry.getIdEntry( ) ) );
        for ( int i = 0; i < choices.length; i += 2 )
        {
            Field choice = new Field( );
            choice.setParentEntry( entry );
            choice.setCode( IEntryTypeService.FIELD_ANSWER_CHOICE );
            choice.setValue( choices [i] );
            choice.setTitle( choices [i + 1] );
            FieldHome.create( choice );
            _cleanups.add( ( ) -> FieldHome.remove( choice.getIdField( ) ) );
        }
        Question question = new Question( );
        question.setTitle( "question" );
        question.setCode( strCode );
        question.setColumnTitle( "column" );
        question.setIdEntry( entry.getIdEntry( ) );
        question.setIdStep( step.getId( ) );
        QuestionHome.create( question );
        _cleanups.add( ( ) -> QuestionHome.remove( question.getId( ) ) );
    }
}
